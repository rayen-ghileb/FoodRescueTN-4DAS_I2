package foodrescuetn4das_i2.matching.service;

import foodrescuetn4das_i2.matching.client.DonationClient;
import foodrescuetn4das_i2.matching.client.PartnerClient;
import foodrescuetn4das_i2.matching.client.RemoteCall;
import foodrescuetn4das_i2.matching.client.VolunteerClient;
import foodrescuetn4das_i2.matching.entity.*;
import foodrescuetn4das_i2.matching.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;

@Service
@Transactional
public class MatchingService {
    private static final Logger LOG = LoggerFactory.getLogger(MatchingService.class);
    /** Same limit as the eligibility rule of Partner Registry. */
    private static final int MIN_TRUST_SCORE = 40;

    private final DonationMatchRepository matchRepo;
    private final PickupRepository pickupRepo;
    private final DriverAssignmentRepository assignmentRepo;
    private final PickupStatusHistoryRepository historyRepo;
    private final LocalAssociationCandidateRepository candidateRepo;
    private final DomainEventRecorder events;
    private final DonationClient donation;
    private final PartnerClient partners;
    private final VolunteerClient volunteers;

    public MatchingService(DonationMatchRepository matchRepo, PickupRepository pickupRepo,
                           DriverAssignmentRepository assignmentRepo, PickupStatusHistoryRepository historyRepo,
                           LocalAssociationCandidateRepository candidateRepo, DomainEventRecorder events,
                           DonationClient donation, PartnerClient partners, VolunteerClient volunteers) {
        this.matchRepo = matchRepo;
        this.pickupRepo = pickupRepo;
        this.assignmentRepo = assignmentRepo;
        this.historyRepo = historyRepo;
        this.candidateRepo = candidateRepo;
        this.events = events;
        this.donation = donation;
        this.partners = partners;
        this.volunteers = volunteers;
    }

    /** An association asks for part of an offer. The stock is held in the Donation service until the delivery. */
    public DonationMatch createMatch(UUID offerId, String associationId, String foodItemId, BigDecimal quantityKg) {
        DonationClient.Offer offer = RemoteCall.call("Donation Offer", "Offer not found",
                "Offer not available", () -> donation.getOffer(offerId.toString()));
        if (!"AVAILABLE".equals(offer.status()))
            throw conflict("The offer is not available (status " + offer.status() + ")");

        PartnerClient.Partner association = getPartner(associationId);
        if (!"ASSOCIATION".equals(association.type()) && !"FOOD_BANK".equals(association.type()))
            throw conflict(association.name() + " is not an association");
        PartnerClient.Eligibility eligibility = RemoteCall.call("Partner Registry", "Association not found",
                "Association not eligible", () -> partners.checkEligibility(associationId));
        if (!eligibility.eligible()) throw conflict(eligibility.message());

        DonationClient.Item item = offer.items().stream()
                .filter(i -> foodItemId == null || i.id().equals(foodItemId))
                .filter(i -> "kg".equalsIgnoreCase(i.unit()) && i.quantityAvailable().compareTo(quantityKg) >= 0)
                .findFirst()
                .orElseThrow(() -> conflict("The offer has no item with " + quantityKg.toPlainString() + " kg left"));

        DonationMatch match = newMatch(offerId, associationId, quantityKg);
        match.setDonorPartnerId(offer.donorPartnerId());
        match.setGovernorate(getPartner(offer.donorPartnerId()).governorate());
        match.setFoodCategory(item.category());
        match.setPickupLatitude(offer.pickupLocation().latitude());
        match.setPickupLongitude(offer.pickupLocation().longitude());
        match = matchRepo.saveAndFlush(match);

        // Last step: if the stock was taken meanwhile, the match is rolled back.
        String matchId = match.getId().toString();
        match.setReservationId(RemoteCall.call("Donation Offer", "Offer not found",
                "The offer no longer has enough stock", () -> donation.reserve(offerId.toString(),
                        new DonationClient.ReservationRequest(item.id(), quantityKg, "MATCH", matchId))).id());
        return match;
    }

    /**
     * Automatic matching of a new offer: the verified association of the same governorate with the best
     * trust score. Without one, the offer stays available and associations can still ask for it.
     */
    public void proposeMatch(UUID offerId) {
        if (matchRepo.existsByOfferIdAndStatusIn(offerId, List.of("PENDING", "CONFIRMED"))) return;
        DonationClient.Offer offer = RemoteCall.call("Donation Offer", "Offer not found",
                "Offer not available", () -> donation.getOffer(offerId.toString()));
        Optional<DonationClient.Item> item = offer.items().stream()
                .filter(i -> "kg".equalsIgnoreCase(i.unit()) && i.quantityAvailable().signum() > 0).findFirst();
        if (!"AVAILABLE".equals(offer.status()) || item.isEmpty()) return;

        String governorate = getPartner(offer.donorPartnerId()).governorate();
        Optional<PartnerClient.Partner> association = RemoteCall.call("Partner Registry", "Not found", "Refused",
                        () -> partners.findVerifiedAssociations(governorate)).content().stream()
                .filter(partner -> partner.trustScore() >= MIN_TRUST_SCORE)
                .max(Comparator.comparingInt(PartnerClient.Partner::trustScore));
        if (association.isEmpty()) {
            LOG.info("No verified association in {} for offer {}", governorate, offerId);
            return;
        }
        createMatch(offerId, association.get().id(), item.get().id(), item.get().quantityAvailable());
    }

    private DonationMatch newMatch(UUID offerId, String associationId, BigDecimal quantityKg) {
        DonationMatch match = new DonationMatch();
        match.setOfferId(offerId);
        match.setAssociationId(associationId);
        match.setQuantityKg(quantityKg);
        match.setStatus("PENDING");
        match.setMatchedAt(LocalDateTime.now());
        return matchRepo.save(match);
    }

    private PartnerClient.Partner getPartner(String id) {
        return RemoteCall.call("Partner Registry", "Partner " + id + " not found", "Partner refused",
                () -> partners.getPartner(id));
    }

    private void releaseStock(DonationMatch match) {
        if (match.getReservationId() == null) return;
        try {
            RemoteCall.call("Donation Offer", "Reservation not found", "Reservation already closed",
                    () -> donation.release(match.getReservationId()));
        } catch (ResponseStatusException e) {
            if (e.getStatusCode() == HttpStatus.SERVICE_UNAVAILABLE) throw e;
            LOG.info("Reservation {} was already closed", match.getReservationId());
        }
    }

    @Transactional(readOnly = true)
    public List<VolunteerClient.Candidate> availableDrivers(UUID pickupId) {
        return findDrivers(getPickup(pickupId));
    }

    private List<VolunteerClient.Candidate> findDrivers(Pickup pickup) {
        DonationMatch match = pickup.getDonationMatch();
        if (match.getPickupLatitude() == null || match.getPickupLongitude() == null)
            throw conflict("This pickup has no location");
        return RemoteCall.call("Volunteer Driver", "No driver found", "No driver available",
                        () -> volunteers.findAvailable(match.getPickupLatitude(), match.getPickupLongitude())).stream()
                .sorted(Comparator.comparingDouble(VolunteerClient.Candidate::distanceKm)).toList();
    }

    private VolunteerClient.Slot freeSlot(Pickup pickup, UUID driverId) {
        OffsetDateTime time = pickup.getScheduledAt().atZone(ZoneId.systemDefault()).toOffsetDateTime();
        return findDrivers(pickup).stream()
                .filter(candidate -> candidate.driverId().equals(driverId))
                .flatMap(candidate -> candidate.availableSlots().stream())
                .filter(slot -> !time.isBefore(slot.startsAt()) && !time.isAfter(slot.endsAt()))
                .findFirst()
                .orElseThrow(() -> conflict("This driver is not available near the pickup point at that time"));
    }

    /** The delivery must not fail because the Volunteer service is down: the slot is only informative here. */
    private void freeDriver(DriverAssignment assignment) {
        if (assignment.getSlotId() == null) return;
        try {
            RemoteCall.call("Volunteer Driver", "Slot not found", "Slot already free",
                    () -> volunteers.releaseSlot(assignment.getSlotId()));
        } catch (ResponseStatusException e) {
            LOG.warn("Slot {} not released: {}", assignment.getSlotId(), e.getReason());
        }
    }

    /** Only the driver of the pickup changes its status. */
    @Transactional(readOnly = true)
    public void checkAssignedDriver(UUID pickupId, String userId) {
        getPickup(pickupId);
        boolean assigned = assignmentRepo.findByPickup_IdAndStatus(pickupId, "ASSIGNED").stream()
                .anyMatch(a -> a.getDriverUserId() != null && a.getDriverUserId().toString().equals(userId));
        if (!assigned)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This pickup is not assigned to you");
    }

    private static Map<String, Object> data(Object... keysAndValues) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) data.put((String) keysAndValues[i], keysAndValues[i + 1]);
        return data;
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    public DonationMatch createNearestMatch(UUID offerId, String category, BigDecimal quantityKg,
                                            double latitude, double longitude, double maxDistanceMeters) {
        if (offerId == null || category == null || category.isBlank() || quantityKg == null || quantityKg.signum() <= 0
                || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180
                || maxDistanceMeters <= 0 || maxDistanceMeters > 100_000) {
            throw badRequest("Invalid auto-match request");
        }
        LocalAssociationCandidate candidate = candidateRepo.nearestSuitable(category, quantityKg,
                        latitude, longitude, maxDistanceMeters)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No verified association with sufficient capacity within the search radius"));
        LocalAssociationCandidate locked = candidateRepo.lockById(candidate.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Candidate disappeared"));
        if (!locked.isVerified() || !locked.getAcceptedCategory().equalsIgnoreCase(category)
                || locked.getAvailableCapacityKg().compareTo(quantityKg) < 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Association capacity changed; retry");
        }
        locked.setAvailableCapacityKg(locked.getAvailableCapacityKg().subtract(quantityKg));
        candidateRepo.save(locked);
        DonationMatch match = newMatch(offerId, locked.getId().toString(), quantityKg);
        match.setDistanceM((int)Math.round(haversineMetres(latitude, longitude,
                locked.getLatitude(), locked.getLongitude())));
        return matchRepo.save(match);
    }

    private static double haversineMetres(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1), dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.pow(Math.sin(dLon / 2), 2);
        return 6_371_000.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    @Transactional(readOnly = true)
    public List<DonationMatch> listMatches(String associationId) {
        return associationId == null ? matchRepo.findAllByOrderByMatchedAtDesc()
                : matchRepo.findByAssociationIdOrderByMatchedAtDesc(associationId);
    }

    @Transactional(readOnly = true)
    public DonationMatch getMatch(UUID id) {
        return matchRepo.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Match not found"));
    }

    public DonationMatch cancelPendingMatch(UUID matchId) {
        DonationMatch match = getMatch(matchId);
        if (!"PENDING".equals(match.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a pending match can be cancelled directly");
        match.setStatus("CANCELLED");
        releaseLocalCapacity(match);
        events.record("MatchCancelled", match.getId(), data("matchId", match.getId()));
        match = matchRepo.saveAndFlush(match);
        releaseStock(match);
        return match;
    }

    private void releaseLocalCapacity(DonationMatch match) {
        if (match.getDistanceM() == null) return;
        candidateRepo.lockById(UUID.fromString(match.getAssociationId())).ifPresent(c -> {
            c.setAvailableCapacityKg(c.getAvailableCapacityKg().add(match.getQuantityKg()));
            candidateRepo.save(c);
        });
    }

    public Pickup createPickup(UUID matchId, LocalDateTime scheduledAt, String actor) {
        if (scheduledAt == null || !scheduledAt.isAfter(LocalDateTime.now()))
            throw badRequest("Pickup must be scheduled in the future");
        DonationMatch match = getMatch(matchId);
        if (!"PENDING".equals(match.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending matches can be scheduled");
        if (pickupRepo.existsByDonationMatch_Id(matchId))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pickup already exists for this match");
        Pickup pickup = new Pickup();
        pickup.setDonationMatch(match);
        pickup.setScheduledAt(scheduledAt);
        pickup.setStatus("SCHEDULED");
        pickup = pickupRepo.saveAndFlush(pickup);
        recordStatus(pickup, null, "SCHEDULED", actor);
        match.setStatus("CONFIRMED");
        matchRepo.save(match);
        events.record("MatchConfirmed", match.getId(), data(
                "matchId", match.getId(), "offerId", match.getOfferId(),
                "associationId", match.getAssociationId(), "donorPartnerId", match.getDonorPartnerId(),
                "quantityKg", match.getQuantityKg(), "scheduledAt", scheduledAt.toString()));
        return pickup;
    }

    @Transactional(readOnly = true)
    public Pickup getPickup(UUID id) {
        return pickupRepo.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Pickup not found"));
    }

    @Transactional(readOnly = true)
    public List<Pickup> listPickups(UUID driverId) {
        return driverId == null ? pickupRepo.findAll() : pickupRepo.findActiveByDriver(driverId);
    }

    public DriverAssignment assignDriver(UUID pickupId, UUID driverId, String actor) {
        if (driverId == null) throw badRequest("Driver ID is required");
        Pickup pickup = lockedPickup(pickupId);
        if (!"SCHEDULED".equals(pickup.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Driver assignment requires SCHEDULED pickup");
        if (assignmentRepo.existsByPickup_IdAndStatus(pickupId, "ASSIGNED"))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A driver is already assigned");
        VolunteerClient.Slot slot = freeSlot(pickup, driverId);
        VolunteerClient.Driver driver = RemoteCall.call("Volunteer Driver", "Driver not found",
                "Driver not available", () -> volunteers.getDriver(driverId));

        DriverAssignment assignment = new DriverAssignment();
        assignment.setPickup(pickup);
        assignment.setDriverId(driverId);
        assignment.setAssignedAt(LocalDateTime.now());
        assignment.setStatus("ASSIGNED");
        assignment.setSlotId(slot.id());
        assignment.setDriverUserId(driver.userId());
        assignment = assignmentRepo.saveAndFlush(assignment);
        pickup.setStatus("ASSIGNED");
        recordStatus(pickup, "SCHEDULED", "ASSIGNED", actor);
        events.record("DriverAssigned", pickup.getId(), data("pickupId", pickupId, "driverId", driverId,
                "driverUserId", driver.userId(), "scheduledAt", pickup.getScheduledAt().toString()));
        // Last step: if the slot was taken meanwhile, the assignment is rolled back.
        RemoteCall.call("Volunteer Driver", "The slot no longer exists", "The driver has just been booked",
                () -> volunteers.bookSlot(slot.id()));
        return assignment;
    }

    public DriverAssignment cancelAssignment(UUID assignmentId, String actor) {
        DriverAssignment assignment = assignmentRepo.findById(assignmentId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
        Pickup pickup = lockedPickup(assignment.getPickup().getId());
        if (!"ASSIGNED".equals(assignment.getStatus()) || !"ASSIGNED".equals(pickup.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an active assignment can be cancelled");
        assignment.setStatus("CANCELLED");
        pickup.setStatus("SCHEDULED");
        recordStatus(pickup, "ASSIGNED", "SCHEDULED", actor);
        assignment = assignmentRepo.saveAndFlush(assignment);
        freeDriver(assignment);
        return assignment;
    }

    public Pickup updatePickupStatus(UUID pickupId, String status, String actor) {
        if (status == null || status.isBlank()) throw badRequest("Status is required");
        Pickup pickup = lockedPickup(pickupId);
        String old = pickup.getStatus();
        String next = status.trim().toUpperCase(Locale.ROOT);
        if (old.equals(next)) return pickup; // Idempotent repeated request.
        boolean valid = switch (old) {
            case "SCHEDULED" -> next.equals("CANCELLED");
            case "ASSIGNED" -> next.equals("IN_TRANSIT") || next.equals("CANCELLED");
            case "IN_TRANSIT" -> next.equals("DELIVERED");
            default -> false;
        };
        if (!valid) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Invalid status transition: " + old + " -> " + next);
        pickup.setStatus(next);
        if ("DELIVERED".equals(next)) {
            pickup.setDeliveredAt(LocalDateTime.now());
            pickup.getDonationMatch().setStatus("FULFILLED");
            matchRepo.save(pickup.getDonationMatch());
            assignmentRepo.findByPickup_IdAndStatus(pickupId, "ASSIGNED")
                    .forEach(a -> { a.setStatus("COMPLETED"); assignmentRepo.save(a); freeDriver(a); });
            DonationMatch match = pickup.getDonationMatch();
            events.record("DeliveryCompleted", pickup.getId(), data(
                    "pickupId", pickup.getId(), "matchId", match.getId(), "foodKg", match.getQuantityKg(),
                    "governorate", match.getGovernorate(), "donorPartnerId", match.getDonorPartnerId(),
                    "foodCategory", match.getFoodCategory()));
        }
        if ("CANCELLED".equals(next)) {
            pickup.getDonationMatch().setStatus("CANCELLED");
            releaseLocalCapacity(pickup.getDonationMatch());
            matchRepo.save(pickup.getDonationMatch());
            events.record("PickupCancelled", pickup.getId(), data(
                    "pickupId", pickup.getId(), "matchId", pickup.getDonationMatch().getId()));
            assignmentRepo.findByPickup_IdAndStatus(pickupId, "ASSIGNED")
                    .forEach(a -> { a.setStatus("CANCELLED"); assignmentRepo.save(a); freeDriver(a); });
            releaseStock(pickup.getDonationMatch());
        }
        recordStatus(pickup, old, next, actor);
        return pickupRepo.save(pickup);
    }

    @Transactional(readOnly = true)
    public List<PickupStatusHistory> statusHistory(UUID pickupId) {
        getPickup(pickupId);
        return historyRepo.findByPickup_IdOrderByChangedAtAsc(pickupId);
    }

    private Pickup lockedPickup(UUID id) {
        return pickupRepo.lockById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Pickup not found"));
    }

    private void recordStatus(Pickup pickup, String oldStatus, String newStatus, String actor) {
        PickupStatusHistory history = new PickupStatusHistory();
        history.setPickup(pickup);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(actor == null || actor.isBlank() ? "system" : actor.substring(0, Math.min(100, actor.length())));
        history.setChangedAt(LocalDateTime.now());
        historyRepo.save(history);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}

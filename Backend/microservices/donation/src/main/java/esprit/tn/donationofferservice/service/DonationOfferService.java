package esprit.tn.donationofferservice.service;

import esprit.tn.donationofferservice.dto.OfferRequest;
import esprit.tn.donationofferservice.dto.PhotoRequest;
import esprit.tn.donationofferservice.exception.ConflictException;
import esprit.tn.donationofferservice.exception.ResourceNotFoundException;
import esprit.tn.donationofferservice.messaging.OfferEventPublisher;
import esprit.tn.donationofferservice.model.*;
import esprit.tn.donationofferservice.repository.DonationOfferRepository;
import esprit.tn.donationofferservice.repository.StockReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DonationOfferService {

    private final DonationOfferRepository offerRepository;
    private final StockReservationRepository reservationRepository;
    private final DonorVerifier donorVerifier;
    private final OfferEventPublisher events;

    public DonationOffer create(OfferRequest request) {
        validatePickupWindow(request);
        donorVerifier.check(request.donorPartnerId());

        DonationOffer offer = new DonationOffer();
        offer.setId(UUID.randomUUID().toString());
        offer.setDonorPartnerId(request.donorPartnerId());
        applyRequest(offer, request);
        offer.setStatus(OfferStatus.AVAILABLE);
        offer = offerRepository.save(offer);
        events.published(offer);
        return offer;
    }

    public DonationOffer getById(String id) {
        return offerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found: " + id));
    }

    public List<DonationOffer> list(String donorPartnerId, OfferStatus status) {
        if (donorPartnerId != null) {
            return offerRepository.findByDonorPartnerId(donorPartnerId);
        }
        if (status != null) {
            return offerRepository.findByStatus(status);
        }
        return offerRepository.findAll();
    }

    public DonationOffer update(String id, OfferRequest request) {
        DonationOffer offer = getById(id);
        if (offer.getStatus() != OfferStatus.AVAILABLE
                || reservationRepository.existsByOfferIdAndStatus(id, ReservationStatus.ACTIVE)) {
            throw new ConflictException("Only available offers without active reservations can be updated");
        }
        validatePickupWindow(request);
        applyRequest(offer, request);
        return offerRepository.save(offer);
    }

    public DonationOffer cancel(String id) {
        DonationOffer offer = getById(id);
        if (offer.getStatus() == OfferStatus.CANCELLED || offer.getStatus() == OfferStatus.COMPLETED) {
            throw new ConflictException("Offer is already " + offer.getStatus());
        }
        List<StockReservation> active =
                reservationRepository.findByOfferIdAndStatus(id, ReservationStatus.ACTIVE);
        active.forEach(r -> r.setStatus(ReservationStatus.RELEASED));
        reservationRepository.saveAll(active);

        offer.setStatus(OfferStatus.CANCELLED);
        return offerRepository.save(offer);
    }

    public DonationOffer addPhoto(String id, PhotoRequest request) {
        DonationOffer offer = getById(id);
        OfferPhoto photo = new OfferPhoto();
        photo.setId(UUID.randomUUID().toString());
        photo.setFileUrl(request.fileUrl());
        photo.setUploadedAt(Instant.now());
        offer.getPhotos().add(photo);
        return offerRepository.save(offer);
    }

    private void applyRequest(DonationOffer offer, OfferRequest r) {
        offer.setPickupWindowStart(r.pickupWindowStart());
        offer.setPickupWindowEnd(r.pickupWindowEnd());

        PickupLocation location = new PickupLocation();
        location.setId(UUID.randomUUID().toString());
        location.setAddress(r.pickupLocation().address());
        location.setLatitude(r.pickupLocation().latitude());
        location.setLongitude(r.pickupLocation().longitude());
        offer.setPickupLocation(location);

        List<FoodItem> items = new ArrayList<>();
        for (OfferRequest.Item i : r.items()) {
            FoodItem item = new FoodItem();
            item.setId(UUID.randomUUID().toString());
            item.setName(i.name());
            item.setCategory(i.category());
            item.setQuantityAvailable(i.quantity());
            item.setUnit(i.unit());
            item.setExpiresAt(i.expiresAt());
            items.add(item);
        }
        offer.setItems(items);
    }

    private void validatePickupWindow(OfferRequest r) {
        if (!r.pickupWindowEnd().isAfter(r.pickupWindowStart())) {
            throw new ConflictException("pickupWindowEnd must be after pickupWindowStart");
        }
    }
}
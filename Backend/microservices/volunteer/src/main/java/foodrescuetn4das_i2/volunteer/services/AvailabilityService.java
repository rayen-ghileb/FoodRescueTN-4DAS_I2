package foodrescuetn4das_i2.volunteer.services;

import foodrescuetn4das_i2.volunteer.dto.request.AvailabilitySlotRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateAvailabilityRequest;
import foodrescuetn4das_i2.volunteer.dto.response.AvailabilitySlotResponse;
import foodrescuetn4das_i2.volunteer.entities.AvailabilitySlot;
import foodrescuetn4das_i2.volunteer.entities.DriverProfile;
import foodrescuetn4das_i2.volunteer.entities.SlotStatus;
import foodrescuetn4das_i2.volunteer.repositories.AvailabilitySlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class AvailabilityService {

    private final DriverProfileService driverProfileService;
    private final AvailabilitySlotRepository availabilitySlotRepository;

    public AvailabilityService(
            DriverProfileService driverProfileService,
            AvailabilitySlotRepository availabilitySlotRepository
    ) {
        this.driverProfileService = driverProfileService;
        this.availabilitySlotRepository = availabilitySlotRepository;
    }

    public List<AvailabilitySlotResponse> replaceForUser(UUID userId, UpdateAvailabilityRequest request) {
        DriverProfile driver = driverProfileService.findByUserId(userId);
        return replaceForDriver(driver, request);
    }

    public List<AvailabilitySlotResponse> replaceForDriver(
            UUID driverId,
            UUID userId,
            UpdateAvailabilityRequest request
    ) {
        DriverProfile driver = driverProfileService.findById(driverId);
        if (!driver.getUserId().equals(userId)) {
            throw new DomainNotFoundException("Driver profile not found");
        }
        return replaceForDriver(driver, request);
    }

    private List<AvailabilitySlotResponse> replaceForDriver(
            DriverProfile driver,
            UpdateAvailabilityRequest request
    ) {
        List<AvailabilitySlot> existing = availabilitySlotRepository
                .findAllByDriverIdForUpdate(driver.getId());
        if (existing.stream().anyMatch(slot -> slot.getStatus() == SlotStatus.BOOKED)) {
            throw new DomainConflictException("Availability cannot be replaced while a slot is booked");
        }

        List<AvailabilitySlotRequest> requestedSlots = new ArrayList<>(request.slots());
        validateNoOverlaps(requestedSlots);

        availabilitySlotRepository.deleteAll(existing);
        availabilitySlotRepository.flush();

        List<AvailabilitySlot> slots = requestedSlots.stream()
                .map(slotRequest -> newSlot(driver, slotRequest))
                .toList();
        return availabilitySlotRepository.saveAll(slots).stream()
                .map(AvailabilityService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AvailabilitySlotResponse> listForUser(UUID userId) {
        DriverProfile driver = driverProfileService.findByUserId(userId);
        return availabilitySlotRepository.findAllByDriverIdOrderByStartsAtAsc(driver.getId()).stream()
                .map(AvailabilityService::toResponse)
                .toList();
    }

    public AvailabilitySlotResponse book(UUID slotId) {
        AvailabilitySlot slot = findSlotForUpdate(slotId);
        if (slot.getStatus() != SlotStatus.FREE) {
            throw new DomainConflictException("Availability slot is already booked");
        }
        slot.setStatus(SlotStatus.BOOKED);
        return toResponse(slot);
    }

    public AvailabilitySlotResponse release(UUID slotId) {
        AvailabilitySlot slot = findSlotForUpdate(slotId);
        if (slot.getStatus() != SlotStatus.BOOKED) {
            throw new DomainConflictException("Availability slot is not booked");
        }
        slot.setStatus(SlotStatus.FREE);
        return toResponse(slot);
    }

    private AvailabilitySlot findSlotForUpdate(UUID slotId) {
        return availabilitySlotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new DomainNotFoundException("Availability slot not found"));
    }

    private static AvailabilitySlot newSlot(DriverProfile driver, AvailabilitySlotRequest request) {
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new IllegalArgumentException("Availability slot end must be after its start");
        }
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setDriver(driver);
        slot.setStartsAt(request.startsAt());
        slot.setEndsAt(request.endsAt());
        slot.setStatus(SlotStatus.FREE);
        return slot;
    }

    private static void validateNoOverlaps(List<AvailabilitySlotRequest> slots) {
        List<AvailabilitySlotRequest> ordered = slots.stream()
                .sorted((first, second) -> OffsetDateTime.timeLineOrder()
                        .compare(first.startsAt(), second.startsAt()))
                .toList();
        for (int i = 0; i < ordered.size(); i++) {
            AvailabilitySlotRequest current = ordered.get(i);
            if (!current.endsAt().isAfter(current.startsAt())) {
                throw new IllegalArgumentException("Availability slot end must be after its start");
            }
            if (i > 0) {
                OffsetDateTime previousEnd = ordered.get(i - 1).endsAt();
                if (current.startsAt().isBefore(previousEnd)) {
                    throw new DomainConflictException("Availability slots cannot overlap");
                }
            }
        }
    }

    private static AvailabilitySlotResponse toResponse(AvailabilitySlot slot) {
        return new AvailabilitySlotResponse(
                slot.getId(),
                slot.getDriver().getId(),
                slot.getStartsAt(),
                slot.getEndsAt(),
                slot.getStatus()
        );
    }
}

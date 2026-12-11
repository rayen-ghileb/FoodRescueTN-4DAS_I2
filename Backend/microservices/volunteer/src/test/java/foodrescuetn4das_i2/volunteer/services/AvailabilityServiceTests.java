package foodrescuetn4das_i2.volunteer.services;

import foodrescuetn4das_i2.volunteer.dto.request.AvailabilitySlotRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateAvailabilityRequest;
import foodrescuetn4das_i2.volunteer.entities.AvailabilitySlot;
import foodrescuetn4das_i2.volunteer.entities.DriverProfile;
import foodrescuetn4das_i2.volunteer.entities.SlotStatus;
import foodrescuetn4das_i2.volunteer.repositories.AvailabilitySlotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceTests {

    @Mock
    private DriverProfileService driverProfileService;

    @Mock
    private AvailabilitySlotRepository availabilitySlotRepository;

    private AvailabilityService availabilityService;

    @BeforeEach
    void setUp() {
        availabilityService = new AvailabilityService(driverProfileService, availabilitySlotRepository);
    }

    @Test
    void rejectsOverlappingWindowsBeforeReplacingExistingAvailability() {
        UUID userId = UUID.randomUUID();
        DriverProfile driver = new DriverProfile();
        driver.setId(UUID.randomUUID());
        OffsetDateTime start = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        var request = new UpdateAvailabilityRequest(List.of(
                new AvailabilitySlotRequest(start, start.plusHours(2)),
                new AvailabilitySlotRequest(start.plusHours(1), start.plusHours(3))
        ));
        when(driverProfileService.findByUserId(userId)).thenReturn(driver);
        when(availabilitySlotRepository.findAllByDriverIdForUpdate(driver.getId())).thenReturn(List.of());

        assertThrows(DomainConflictException.class, () -> availabilityService.replaceForUser(userId, request));
        verify(availabilitySlotRepository, never()).deleteAll(org.mockito.ArgumentMatchers.<AvailabilitySlot>anyList());
    }

    @Test
    void preventsReplacingAvailabilityWhenAnExistingSlotIsBooked() {
        UUID userId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        DriverProfile driver = new DriverProfile();
        driver.setId(driverId);
        AvailabilitySlot bookedSlot = new AvailabilitySlot();
        bookedSlot.setStatus(SlotStatus.BOOKED);

        when(driverProfileService.findByUserId(userId)).thenReturn(driver);
        when(availabilitySlotRepository.findAllByDriverIdForUpdate(driverId)).thenReturn(List.of(bookedSlot));

        assertThrows(
                DomainConflictException.class,
                () -> availabilityService.replaceForUser(userId, new UpdateAvailabilityRequest(List.of()))
        );
        verify(availabilitySlotRepository, never()).deleteAll(org.mockito.ArgumentMatchers.<AvailabilitySlot>anyList());
    }

    @Test
    void booksAndReleasesSlotsOnlyFromTheExpectedState() {
        UUID slotId = UUID.randomUUID();
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setId(slotId);
        slot.setDriver(new DriverProfile());
        slot.setStatus(SlotStatus.FREE);
        when(availabilitySlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(slot));

        assertEquals(SlotStatus.BOOKED, availabilityService.book(slotId).status());
        assertEquals(SlotStatus.FREE, availabilityService.release(slotId).status());
    }

    @Test
    void refusesToBookAnAlreadyBookedSlot() {
        UUID slotId = UUID.randomUUID();
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setDriver(new DriverProfile());
        slot.setStatus(SlotStatus.BOOKED);
        when(availabilitySlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(slot));

        assertThrows(DomainConflictException.class, () -> availabilityService.book(slotId));
    }
}

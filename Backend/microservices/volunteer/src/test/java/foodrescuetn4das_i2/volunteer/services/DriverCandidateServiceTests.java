package foodrescuetn4das_i2.volunteer.services;

import foodrescuetn4das_i2.volunteer.entities.DriverLocation;
import foodrescuetn4das_i2.volunteer.entities.DriverProfile;
import foodrescuetn4das_i2.volunteer.entities.AvailabilitySlot;
import foodrescuetn4das_i2.volunteer.entities.SlotStatus;
import foodrescuetn4das_i2.volunteer.repositories.AvailabilitySlotRepository;
import foodrescuetn4das_i2.volunteer.entities.Vehicle;
import foodrescuetn4das_i2.volunteer.repositories.DriverLocationRepository;
import foodrescuetn4das_i2.volunteer.repositories.DriverProfileRepository;
import foodrescuetn4das_i2.volunteer.repositories.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverCandidateServiceTests {

    @Mock
    private DriverProfileRepository driverProfileRepository;

    @Mock
    private DriverLocationRepository driverLocationRepository;

    @Mock
    private AvailabilitySlotRepository availabilitySlotRepository;

    @Mock
    private VehicleRepository vehicleRepository;

    private DriverCandidateService candidateService;

    @BeforeEach
    void setUp() {
        candidateService = new DriverCandidateService(
                driverProfileRepository,
                driverLocationRepository,
                availabilitySlotRepository,
                vehicleRepository
        );
    }

    @Test
    void returnsVerifiedAvailableDriversWithinTheirTravelRadius() {
        UUID driverId = UUID.randomUUID();
        DriverProfile driver = new DriverProfile();
        driver.setId(driverId);
        driver.setMaxTravelKm(100);

        DriverLocation location = new DriverLocation();
        location.setId(UUID.randomUUID());
        location.setDriver(driver);
        location.setLatitude(36.8);
        location.setLongitude(10.2);
        location.setUpdatedAt(OffsetDateTime.now());

        Vehicle vehicle = new Vehicle();
        vehicle.setId(UUID.randomUUID());
        vehicle.setDriver(driver);
        vehicle.setType("VAN");
        vehicle.setCapacityKg(new BigDecimal("100.00"));
        vehicle.setRefrigerated(true);
        vehicle.setActive(true);

        when(driverProfileRepository.findAvailableCandidates(any(), any(), any())).thenReturn(List.of(driver));
        when(driverLocationRepository.findFirstByDriverIdOrderByUpdatedAtDescIdDesc(driverId))
                .thenReturn(Optional.of(location));
        when(vehicleRepository.findAllByDriverIdAndActiveTrueOrderByIdAsc(driverId)).thenReturn(List.of(vehicle));
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setId(UUID.randomUUID());
        slot.setDriver(driver);
        slot.setStartsAt(OffsetDateTime.now().minusMinutes(1));
        slot.setEndsAt(OffsetDateTime.now().plusHours(1));
        slot.setStatus(SlotStatus.FREE);
        when(availabilitySlotRepository
                .findAllByDriverIdAndStatusAndStartsAtLessThanEqualAndEndsAtAfterOrderByStartsAtAsc(
                        eq(driverId), eq(SlotStatus.FREE), any(), any()
                )).thenReturn(List.of(slot));

        var candidates = candidateService.findAvailable(36.8, 10.2);

        assertEquals(1, candidates.size());
        assertEquals(driverId, candidates.get(0).driverId());
        assertEquals(0.0, candidates.get(0).distanceKm(), 0.0001);
        assertEquals(1, candidates.get(0).activeVehicles().size());
        assertEquals(slot.getId(), candidates.get(0).availableSlots().get(0).id());
        verify(driverProfileRepository).findAvailableCandidates(any(), any(), any());
    }

    @Test
    void excludesDriversWithoutALocationOrOutsideTheirRadius() {
        UUID locatedDriverId = UUID.randomUUID();
        UUID noLocationDriverId = UUID.randomUUID();
        DriverProfile locatedDriver = new DriverProfile();
        locatedDriver.setId(locatedDriverId);
        locatedDriver.setMaxTravelKm(1);
        DriverProfile noLocationDriver = new DriverProfile();
        noLocationDriver.setId(noLocationDriverId);
        noLocationDriver.setMaxTravelKm(100);

        DriverLocation location = new DriverLocation();
        location.setId(UUID.randomUUID());
        location.setDriver(locatedDriver);
        location.setLatitude(35.0);
        location.setLongitude(10.0);

        when(driverProfileRepository.findAvailableCandidates(any(), any(), any()))
                .thenReturn(List.of(locatedDriver, noLocationDriver));
        when(driverLocationRepository.findFirstByDriverIdOrderByUpdatedAtDescIdDesc(locatedDriverId))
                .thenReturn(Optional.of(location));
        when(driverLocationRepository.findFirstByDriverIdOrderByUpdatedAtDescIdDesc(noLocationDriverId))
                .thenReturn(Optional.empty());

        assertEquals(0, candidateService.findAvailable(36.0, 10.0).size());
        verify(vehicleRepository, org.mockito.Mockito.never())
                .findAllByDriverIdAndActiveTrueOrderByIdAsc(eq(locatedDriverId));
    }
}

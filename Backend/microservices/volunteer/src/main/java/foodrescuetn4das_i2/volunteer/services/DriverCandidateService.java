package foodrescuetn4das_i2.volunteer.services;

import foodrescuetn4das_i2.volunteer.dto.response.DriverCandidateResponse;
import foodrescuetn4das_i2.volunteer.dto.response.DriverLocationResponse;
import foodrescuetn4das_i2.volunteer.dto.response.VehicleResponse;
import foodrescuetn4das_i2.volunteer.dto.response.AvailabilitySlotResponse;
import foodrescuetn4das_i2.volunteer.entities.DriverProfile;
import foodrescuetn4das_i2.volunteer.entities.SlotStatus;
import foodrescuetn4das_i2.volunteer.entities.VerificationStatus;
import foodrescuetn4das_i2.volunteer.repositories.DriverProfileRepository;
import foodrescuetn4das_i2.volunteer.repositories.DriverLocationRepository;
import foodrescuetn4das_i2.volunteer.repositories.AvailabilitySlotRepository;
import foodrescuetn4das_i2.volunteer.repositories.VehicleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class DriverCandidateService {

    private final DriverProfileRepository driverProfileRepository;
    private final DriverLocationRepository driverLocationRepository;
    private final AvailabilitySlotRepository availabilitySlotRepository;
    private final VehicleRepository vehicleRepository;

    public DriverCandidateService(
            DriverProfileRepository driverProfileRepository,
            DriverLocationRepository driverLocationRepository,
            AvailabilitySlotRepository availabilitySlotRepository,
            VehicleRepository vehicleRepository
    ) {
        this.driverProfileRepository = driverProfileRepository;
        this.driverLocationRepository = driverLocationRepository;
        this.availabilitySlotRepository = availabilitySlotRepository;
        this.vehicleRepository = vehicleRepository;
    }

    public List<DriverCandidateResponse> findAvailable(double latitude, double longitude) {
        OffsetDateTime now = OffsetDateTime.now();
        return driverProfileRepository.findAvailableCandidates(
                        VerificationStatus.VERIFIED,
                        SlotStatus.FREE,
                        now
                ).stream()
                .map(driver -> toCandidate(driver, latitude, longitude, now))
                .flatMap(java.util.Optional::stream)
                .toList();
    }

    private java.util.Optional<DriverCandidateResponse> toCandidate(
            DriverProfile driver,
            double searchLatitude,
            double searchLongitude,
            OffsetDateTime now
    ) {
        var location = driverLocationRepository
                .findFirstByDriverIdOrderByUpdatedAtDescIdDesc(driver.getId());
        if (location.isEmpty()) {
            return java.util.Optional.empty();
        }

        double distanceKm = distanceKm(
                searchLatitude,
                searchLongitude,
                location.get().getLatitude(),
                location.get().getLongitude()
        );
        if (distanceKm > driver.getMaxTravelKm()) {
            return java.util.Optional.empty();
        }

        DriverLocationResponse latestLocation = new DriverLocationResponse(
                location.get().getId(),
                driver.getId(),
                location.get().getLatitude(),
                location.get().getLongitude(),
                location.get().getUpdatedAt()
        );
        List<VehicleResponse> activeVehicles = vehicleRepository
                .findAllByDriverIdAndActiveTrueOrderByIdAsc(driver.getId())
                .stream()
                .map(vehicle -> new VehicleResponse(
                        vehicle.getId(),
                        driver.getId(),
                        vehicle.getType(),
                        vehicle.getCapacityKg(),
                        vehicle.getRefrigerated(),
                        vehicle.getActive()
                ))
                .toList();
        List<AvailabilitySlotResponse> availableSlots = availabilitySlotRepository
                .findAllByDriverIdAndStatusAndStartsAtLessThanEqualAndEndsAtAfterOrderByStartsAtAsc(
                        driver.getId(),
                        SlotStatus.FREE,
                        now,
                        now
                )
                .stream()
                .map(slot -> new AvailabilitySlotResponse(
                        slot.getId(),
                        driver.getId(),
                        slot.getStartsAt(),
                        slot.getEndsAt(),
                        slot.getStatus()
                ))
                .toList();

        return java.util.Optional.of(new DriverCandidateResponse(
                driver.getId(),
                distanceKm,
                latestLocation,
                activeVehicles,
                availableSlots
        ));
    }

    private static double distanceKm(double latitude1, double longitude1, double latitude2, double longitude2) {
        double earthRadiusKm = 6371.0088;
        double latitudeDelta = Math.toRadians(latitude2 - latitude1);
        double longitudeDelta = Math.toRadians(longitude2 - longitude1);
        double haversine = Math.pow(Math.sin(latitudeDelta / 2), 2)
                + Math.cos(Math.toRadians(latitude1))
                * Math.cos(Math.toRadians(latitude2))
                * Math.pow(Math.sin(longitudeDelta / 2), 2);
        double boundedHaversine = Math.min(1.0, haversine);
        return earthRadiusKm * 2 * Math.atan2(
                Math.sqrt(boundedHaversine),
                Math.sqrt(1 - boundedHaversine)
        );
    }
}

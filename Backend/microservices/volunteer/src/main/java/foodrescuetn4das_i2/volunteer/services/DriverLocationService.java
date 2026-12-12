package foodrescuetn4das_i2.volunteer.services;

import foodrescuetn4das_i2.volunteer.dto.request.CreateDriverLocationRequest;
import foodrescuetn4das_i2.volunteer.dto.response.DriverLocationResponse;
import foodrescuetn4das_i2.volunteer.entities.DriverLocation;
import foodrescuetn4das_i2.volunteer.repositories.DriverLocationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Service
@Transactional
public class DriverLocationService {

    private final DriverProfileService driverProfileService;
    private final DriverLocationRepository driverLocationRepository;

    public DriverLocationService(
            DriverProfileService driverProfileService,
            DriverLocationRepository driverLocationRepository
    ) {
        this.driverProfileService = driverProfileService;
        this.driverLocationRepository = driverLocationRepository;
    }

    public DriverLocationResponse record(UUID userId, CreateDriverLocationRequest request) {
        DriverLocation location = new DriverLocation();
        location.setDriver(driverProfileService.findByUserId(userId));
        location.setLatitude(request.latitude());
        location.setLongitude(request.longitude());
        location.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC));
        return toResponse(driverLocationRepository.save(location));
    }

    @Transactional(readOnly = true)
    public DriverLocationResponse getLatestForUser(UUID userId) {
        UUID driverId = driverProfileService.findByUserId(userId).getId();
        return driverLocationRepository.findFirstByDriverIdOrderByUpdatedAtDescIdDesc(driverId)
                .map(DriverLocationService::toResponse)
                .orElseThrow(() -> new DomainNotFoundException("Driver location not found"));
    }

    DriverLocationResponse getLatestForDriver(UUID driverId) {
        driverProfileService.findById(driverId);
        return driverLocationRepository.findFirstByDriverIdOrderByUpdatedAtDescIdDesc(driverId)
                .map(DriverLocationService::toResponse)
                .orElseThrow(() -> new DomainNotFoundException("Driver location not found"));
    }

    private static DriverLocationResponse toResponse(DriverLocation location) {
        return new DriverLocationResponse(
                location.getId(),
                location.getDriver().getId(),
                location.getLatitude(),
                location.getLongitude(),
                location.getUpdatedAt()
        );
    }
}

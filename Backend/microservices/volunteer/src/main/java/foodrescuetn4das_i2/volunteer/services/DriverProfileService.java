package foodrescuetn4das_i2.volunteer.services;

import foodrescuetn4das_i2.volunteer.dto.request.CreateDriverProfileRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateDriverProfileRequest;
import foodrescuetn4das_i2.volunteer.dto.response.DriverProfileResponse;
import foodrescuetn4das_i2.volunteer.entities.DriverProfile;
import foodrescuetn4das_i2.volunteer.entities.VerificationStatus;
import foodrescuetn4das_i2.volunteer.repositories.DriverProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class DriverProfileService {

    private final DriverProfileRepository driverProfileRepository;

    public DriverProfileService(DriverProfileRepository driverProfileRepository) {
        this.driverProfileRepository = driverProfileRepository;
    }

    public DriverProfileResponse create(UUID userId, CreateDriverProfileRequest request) {
        if (driverProfileRepository.existsByUserId(userId)) {
            throw new DomainConflictException("A driver profile already exists for this user");
        }

        DriverProfile driver = new DriverProfile();
        driver.setUserId(userId);
        driver.setMaxTravelKm(request.maxTravelKm());
        return toResponse(driverProfileRepository.save(driver));
    }

    @Transactional(readOnly = true)
    public DriverProfileResponse getForUser(UUID userId) {
        return toResponse(findByUserId(userId));
    }

    @Transactional(readOnly = true)
    public DriverProfileResponse getById(UUID driverId) {
        return toResponse(findById(driverId));
    }

    public DriverProfileResponse updateForUser(UUID userId, UpdateDriverProfileRequest request) {
        DriverProfile driver = findByUserId(userId);
        driver.setMaxTravelKm(request.maxTravelKm());
        return toResponse(driver);
    }

    public DriverProfileResponse updateByAdmin(UUID driverId, UpdateDriverProfileRequest request) {
        DriverProfile driver = findById(driverId);
        driver.setMaxTravelKm(request.maxTravelKm());
        return toResponse(driver);
    }

    public DriverProfileResponse updateVerification(UUID driverId, VerificationStatus status) {
        if (status == VerificationStatus.PENDING) {
            throw new IllegalArgumentException("Verification status must be VERIFIED or REJECTED");
        }
        DriverProfile driver = findById(driverId);
        driver.setVerificationStatus(status);
        return toResponse(driver);
    }

    @Transactional(readOnly = true)
    public java.util.List<DriverProfileResponse> listAll() {
        return driverProfileRepository.findAllByOrderByIdAsc().stream()
                .map(DriverProfileService::toResponse)
                .toList();
    }

    DriverProfile findById(UUID driverId) {
        return driverProfileRepository.findById(driverId)
                .orElseThrow(() -> new DomainNotFoundException("Driver profile not found"));
    }

    DriverProfile findByUserId(UUID userId) {
        return driverProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new DomainNotFoundException("Driver profile not found"));
    }

    static DriverProfileResponse toResponse(DriverProfile driver) {
        return new DriverProfileResponse(
                driver.getId(),
                driver.getUserId(),
                driver.getVerificationStatus(),
                driver.getMaxTravelKm()
        );
    }
}

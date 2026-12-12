package foodrescuetn4das_i2.volunteer.services;

import foodrescuetn4das_i2.volunteer.dto.request.CreateVehicleRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateAvailabilityRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateDriverProfileRequest;
import foodrescuetn4das_i2.volunteer.dto.response.AvailabilitySlotResponse;
import foodrescuetn4das_i2.volunteer.dto.response.DriverLocationResponse;
import foodrescuetn4das_i2.volunteer.dto.response.DriverProfileResponse;
import foodrescuetn4das_i2.volunteer.dto.response.VehicleResponse;
import foodrescuetn4das_i2.volunteer.entities.VerificationStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class DriverAdminService {

    private final DriverProfileService driverProfileService;
    private final VehicleService vehicleService;
    private final AvailabilityService availabilityService;
    private final DriverLocationService driverLocationService;

    public DriverAdminService(
            DriverProfileService driverProfileService,
            VehicleService vehicleService,
            AvailabilityService availabilityService,
            DriverLocationService driverLocationService
    ) {
        this.driverProfileService = driverProfileService;
        this.vehicleService = vehicleService;
        this.availabilityService = availabilityService;
        this.driverLocationService = driverLocationService;
    }

    @Transactional(readOnly = true)
    public List<DriverProfileResponse> listDrivers() {
        return driverProfileService.listAll();
    }

    @Transactional(readOnly = true)
    public DriverProfileResponse getDriver(UUID driverId) {
        return driverProfileService.getById(driverId);
    }

    public DriverProfileResponse updateDriver(UUID driverId, UpdateDriverProfileRequest request) {
        return driverProfileService.updateByAdmin(driverId, request);
    }

    public DriverProfileResponse updateVerification(UUID driverId, VerificationStatus status) {
        return driverProfileService.updateVerification(driverId, status);
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> listVehicles(UUID driverId) {
        return vehicleService.listForDriver(driverId);
    }

    public VehicleResponse addVehicle(UUID driverId, CreateVehicleRequest request) {
        return vehicleService.createForAdmin(driverId, request);
    }

    public VehicleResponse updateVehicle(UUID driverId, UUID vehicleId, CreateVehicleRequest request) {
        return vehicleService.updateForAdmin(driverId, vehicleId, request);
    }

    public void deleteVehicle(UUID driverId, UUID vehicleId) {
        vehicleService.deleteForAdmin(driverId, vehicleId);
    }

    @Transactional(readOnly = true)
    public List<AvailabilitySlotResponse> listAvailability(UUID driverId) {
        return availabilityService.listForUser(driverProfileService.findById(driverId).getUserId());
    }

    public List<AvailabilitySlotResponse> replaceAvailability(UUID driverId, UpdateAvailabilityRequest request) {
        return availabilityService.replaceForUser(
                driverProfileService.findById(driverId).getUserId(),
                request
        );
    }

    @Transactional(readOnly = true)
    public DriverLocationResponse getLatestLocation(UUID driverId) {
        return driverLocationService.getLatestForDriver(driverId);
    }
}

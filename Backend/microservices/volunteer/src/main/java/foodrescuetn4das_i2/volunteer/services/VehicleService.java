package foodrescuetn4das_i2.volunteer.services;

import foodrescuetn4das_i2.volunteer.dto.request.CreateVehicleRequest;
import foodrescuetn4das_i2.volunteer.dto.response.VehicleResponse;
import foodrescuetn4das_i2.volunteer.entities.DriverProfile;
import foodrescuetn4das_i2.volunteer.entities.Vehicle;
import foodrescuetn4das_i2.volunteer.repositories.VehicleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class VehicleService {

    private final DriverProfileService driverProfileService;
    private final VehicleRepository vehicleRepository;

    public VehicleService(DriverProfileService driverProfileService, VehicleRepository vehicleRepository) {
        this.driverProfileService = driverProfileService;
        this.vehicleRepository = vehicleRepository;
    }

    public VehicleResponse createForUser(UUID userId, CreateVehicleRequest request) {
        return createForDriver(driverProfileService.findByUserId(userId), request);
    }

    public VehicleResponse createForAdmin(UUID driverId, CreateVehicleRequest request) {
        return createForDriver(driverProfileService.findById(driverId), request);
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> listForUser(UUID userId) {
        DriverProfile driver = driverProfileService.findByUserId(userId);
        return vehicleRepository.findAllByDriverIdOrderByIdAsc(driver.getId()).stream()
                .map(VehicleService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> listForDriver(UUID driverId) {
        driverProfileService.findById(driverId);
        return vehicleRepository.findAllByDriverIdOrderByIdAsc(driverId).stream()
                .map(VehicleService::toResponse)
                .toList();
    }

    public VehicleResponse updateForUser(UUID userId, UUID vehicleId, CreateVehicleRequest request) {
        DriverProfile driver = driverProfileService.findByUserId(userId);
        return updateForDriver(driver.getId(), vehicleId, request);
    }

    public VehicleResponse updateForAdmin(UUID driverId, UUID vehicleId, CreateVehicleRequest request) {
        driverProfileService.findById(driverId);
        return updateForDriver(driverId, vehicleId, request);
    }

    public void deleteForUser(UUID userId, UUID vehicleId) {
        DriverProfile driver = driverProfileService.findByUserId(userId);
        deleteForDriver(driver.getId(), vehicleId);
    }

    public void deleteForAdmin(UUID driverId, UUID vehicleId) {
        driverProfileService.findById(driverId);
        deleteForDriver(driverId, vehicleId);
    }

    private VehicleResponse createForDriver(DriverProfile driver, CreateVehicleRequest request) {
        Vehicle vehicle = new Vehicle();
        vehicle.setDriver(driver);
        apply(vehicle, request);
        return toResponse(vehicleRepository.save(vehicle));
    }

    private VehicleResponse updateForDriver(UUID driverId, UUID vehicleId, CreateVehicleRequest request) {
        Vehicle vehicle = findOwnedVehicle(driverId, vehicleId);
        apply(vehicle, request);
        return toResponse(vehicle);
    }

    private void deleteForDriver(UUID driverId, UUID vehicleId) {
        vehicleRepository.delete(findOwnedVehicle(driverId, vehicleId));
    }

    private Vehicle findOwnedVehicle(UUID driverId, UUID vehicleId) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new DomainNotFoundException("Vehicle not found"));
        if (!vehicle.getDriver().getId().equals(driverId)) {
            throw new DomainNotFoundException("Vehicle not found");
        }
        return vehicle;
    }

    private static void apply(Vehicle vehicle, CreateVehicleRequest request) {
        vehicle.setType(request.type().trim());
        vehicle.setCapacityKg(request.capacityKg());
        vehicle.setRefrigerated(request.refrigerated());
        vehicle.setActive(request.active());
    }

    private static VehicleResponse toResponse(Vehicle vehicle) {
        return new VehicleResponse(
                vehicle.getId(),
                vehicle.getDriver().getId(),
                vehicle.getType(),
                vehicle.getCapacityKg(),
                vehicle.getRefrigerated(),
                vehicle.getActive()
        );
    }
}

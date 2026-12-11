package foodrescuetn4das_i2.volunteer.controllers;

import foodrescuetn4das_i2.volunteer.dto.request.CreateVehicleRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateAvailabilityRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateDriverProfileRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateVerificationStatusRequest;
import foodrescuetn4das_i2.volunteer.dto.response.AvailabilitySlotResponse;
import foodrescuetn4das_i2.volunteer.dto.response.DriverLocationResponse;
import foodrescuetn4das_i2.volunteer.dto.response.DriverProfileResponse;
import foodrescuetn4das_i2.volunteer.dto.response.VehicleResponse;
import foodrescuetn4das_i2.volunteer.services.DriverAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/drivers")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
public class DriverAdminController {

    private final DriverAdminService driverAdminService;

    public DriverAdminController(DriverAdminService driverAdminService) {
        this.driverAdminService = driverAdminService;
    }

    @GetMapping
    @Operation(summary = "List volunteer driver profiles")
    public List<DriverProfileResponse> listDrivers() {
        return driverAdminService.listDrivers();
    }

    @GetMapping("/{driverId}")
    public DriverProfileResponse getDriver(@PathVariable UUID driverId) {
        return driverAdminService.getDriver(driverId);
    }

    @PutMapping("/{driverId}")
    @Operation(summary = "Edit a volunteer driver's profile")
    public DriverProfileResponse updateDriver(
            @PathVariable UUID driverId,
            @Valid @RequestBody UpdateDriverProfileRequest request
    ) {
        return driverAdminService.updateDriver(driverId, request);
    }

    @PatchMapping("/{driverId}/verification")
    @Operation(summary = "Approve or reject driver verification")
    public DriverProfileResponse updateVerification(
            @PathVariable UUID driverId,
            @Valid @RequestBody UpdateVerificationStatusRequest request
    ) {
        return driverAdminService.updateVerification(driverId, request.verificationStatus());
    }

    @GetMapping("/{driverId}/vehicles")
    public List<VehicleResponse> listVehicles(@PathVariable UUID driverId) {
        return driverAdminService.listVehicles(driverId);
    }

    @PostMapping("/{driverId}/vehicles")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse addVehicle(
            @PathVariable UUID driverId,
            @Valid @RequestBody CreateVehicleRequest request
    ) {
        return driverAdminService.addVehicle(driverId, request);
    }

    @PutMapping("/{driverId}/vehicles/{vehicleId}")
    public VehicleResponse updateVehicle(
            @PathVariable UUID driverId,
            @PathVariable UUID vehicleId,
            @Valid @RequestBody CreateVehicleRequest request
    ) {
        return driverAdminService.updateVehicle(driverId, vehicleId, request);
    }

    @DeleteMapping("/{driverId}/vehicles/{vehicleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVehicle(@PathVariable UUID driverId, @PathVariable UUID vehicleId) {
        driverAdminService.deleteVehicle(driverId, vehicleId);
    }

    @GetMapping("/{driverId}/availability")
    public List<AvailabilitySlotResponse> listAvailability(@PathVariable UUID driverId) {
        return driverAdminService.listAvailability(driverId);
    }

    @PutMapping("/{driverId}/availability")
    public List<AvailabilitySlotResponse> replaceAvailability(
            @PathVariable UUID driverId,
            @Valid @RequestBody UpdateAvailabilityRequest request
    ) {
        return driverAdminService.replaceAvailability(driverId, request);
    }

    @GetMapping("/{driverId}/location")
    public DriverLocationResponse getLatestLocation(@PathVariable UUID driverId) {
        return driverAdminService.getLatestLocation(driverId);
    }
}

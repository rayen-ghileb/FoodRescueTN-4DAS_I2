package foodrescuetn4das_i2.volunteer.controllers;

import foodrescuetn4das_i2.volunteer.dto.request.CreateDriverLocationRequest;
import foodrescuetn4das_i2.volunteer.dto.request.CreateDriverProfileRequest;
import foodrescuetn4das_i2.volunteer.dto.request.CreateDriverReviewRequest;
import foodrescuetn4das_i2.volunteer.dto.request.CreateVehicleRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateAvailabilityRequest;
import foodrescuetn4das_i2.volunteer.dto.request.UpdateDriverProfileRequest;
import foodrescuetn4das_i2.volunteer.dto.response.AvailabilitySlotResponse;
import foodrescuetn4das_i2.volunteer.dto.response.DriverLocationResponse;
import foodrescuetn4das_i2.volunteer.dto.response.DriverProfileResponse;
import foodrescuetn4das_i2.volunteer.dto.response.DriverReviewResponse;
import foodrescuetn4das_i2.volunteer.dto.response.VehicleResponse;
import foodrescuetn4das_i2.volunteer.services.AvailabilityService;
import foodrescuetn4das_i2.volunteer.services.DriverLocationService;
import foodrescuetn4das_i2.volunteer.services.DriverProfileService;
import foodrescuetn4das_i2.volunteer.services.DriverReviewService;
import foodrescuetn4das_i2.volunteer.services.UserIdResolver;
import foodrescuetn4das_i2.volunteer.services.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/drivers")
@SecurityRequirement(name = "bearerAuth")
public class DriverController {

    private final DriverProfileService driverProfileService;
    private final VehicleService vehicleService;
    private final AvailabilityService availabilityService;
    private final DriverLocationService driverLocationService;
    private final DriverReviewService driverReviewService;
    private final UserIdResolver userIdResolver;

    public DriverController(
            DriverProfileService driverProfileService,
            VehicleService vehicleService,
            AvailabilityService availabilityService,
            DriverLocationService driverLocationService,
            DriverReviewService driverReviewService,
            UserIdResolver userIdResolver
    ) {
        this.driverProfileService = driverProfileService;
        this.vehicleService = vehicleService;
        this.availabilityService = availabilityService;
        this.driverLocationService = driverLocationService;
        this.driverReviewService = driverReviewService;
        this.userIdResolver = userIdResolver;
    }

    @PostMapping
    @PreAuthorize("hasRole('DRIVER')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create the authenticated driver's profile")
    public DriverProfileResponse createProfile(
            Authentication authentication,
            @Valid @RequestBody CreateDriverProfileRequest request
    ) {
        return driverProfileService.create(userIdResolver.userId(authentication), request);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('DRIVER')")
    @Operation(summary = "Read the authenticated driver's profile")
    public DriverProfileResponse getMyProfile(Authentication authentication) {
        return driverProfileService.getForUser(userIdResolver.userId(authentication));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('DRIVER')")
    @Operation(summary = "Update the authenticated driver's profile")
    public DriverProfileResponse updateMyProfile(
            Authentication authentication,
            @Valid @RequestBody UpdateDriverProfileRequest request
    ) {
        return driverProfileService.updateForUser(userIdResolver.userId(authentication), request);
    }

    @GetMapping("/{driverId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MS2')")
    @Operation(summary = "Read a driver's profile for administration or matching")
    public DriverProfileResponse getProfile(@PathVariable UUID driverId) {
        return driverProfileService.getById(driverId);
    }

    @GetMapping("/me/vehicles")
    @PreAuthorize("hasRole('DRIVER')")
    public List<VehicleResponse> listMyVehicles(Authentication authentication) {
        return vehicleService.listForUser(userIdResolver.userId(authentication));
    }

    @PostMapping("/me/vehicles")
    @PreAuthorize("hasRole('DRIVER')")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse addMyVehicle(
            Authentication authentication,
            @Valid @RequestBody CreateVehicleRequest request
    ) {
        return vehicleService.createForUser(userIdResolver.userId(authentication), request);
    }

    @PutMapping("/me/vehicles/{vehicleId}")
    @PreAuthorize("hasRole('DRIVER')")
    public VehicleResponse updateMyVehicle(
            Authentication authentication,
            @PathVariable UUID vehicleId,
            @Valid @RequestBody CreateVehicleRequest request
    ) {
        return vehicleService.updateForUser(userIdResolver.userId(authentication), vehicleId, request);
    }

    @DeleteMapping("/me/vehicles/{vehicleId}")
    @PreAuthorize("hasRole('DRIVER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMyVehicle(Authentication authentication, @PathVariable UUID vehicleId) {
        vehicleService.deleteForUser(userIdResolver.userId(authentication), vehicleId);
    }

    @GetMapping("/me/availability")
    @PreAuthorize("hasRole('DRIVER')")
    public List<AvailabilitySlotResponse> listMyAvailability(Authentication authentication) {
        return availabilityService.listForUser(userIdResolver.userId(authentication));
    }

    @PutMapping("/me/availability")
    @PreAuthorize("hasRole('DRIVER')")
    public List<AvailabilitySlotResponse> replaceMyAvailability(
            Authentication authentication,
            @Valid @RequestBody UpdateAvailabilityRequest request
    ) {
        return availabilityService.replaceForUser(userIdResolver.userId(authentication), request);
    }

    @PutMapping("/{driverId}/availability")
    @PreAuthorize("hasRole('DRIVER')")
    @Operation(summary = "Update availability for the authenticated driver's profile")
    public List<AvailabilitySlotResponse> replaceAvailability(
            @PathVariable UUID driverId,
            Authentication authentication,
            @Valid @RequestBody UpdateAvailabilityRequest request
    ) {
        return availabilityService.replaceForDriver(driverId, userIdResolver.userId(authentication), request);
    }

    @PostMapping("/me/location")
    @PreAuthorize("hasRole('DRIVER')")
    @ResponseStatus(HttpStatus.CREATED)
    public DriverLocationResponse recordMyLocation(
            Authentication authentication,
            @Valid @RequestBody CreateDriverLocationRequest request
    ) {
        return driverLocationService.record(userIdResolver.userId(authentication), request);
    }

    @GetMapping("/me/location")
    @PreAuthorize("hasRole('DRIVER')")
    public DriverLocationResponse getMyLatestLocation(Authentication authentication) {
        return driverLocationService.getLatestForUser(userIdResolver.userId(authentication));
    }

    @PostMapping("/{driverId}/reviews")
    @PreAuthorize("hasAnyRole('ASSOCIATION', 'DONOR', 'ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit a driver review for a completed pickup")
    public DriverReviewResponse createReview(
            @PathVariable UUID driverId,
            Authentication authentication,
            @Valid @RequestBody CreateDriverReviewRequest request
    ) {
        return driverReviewService.create(driverId, userIdResolver.userId(authentication), request);
    }

    @GetMapping("/{driverId}/reviews")
    @PreAuthorize("hasAnyRole('DRIVER', 'ASSOCIATION', 'DONOR', 'ADMIN', 'MS2')")
    public List<DriverReviewResponse> listReviews(@PathVariable UUID driverId) {
        return driverReviewService.listForDriver(driverId);
    }
}

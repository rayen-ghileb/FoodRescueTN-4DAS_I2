package foodrescuetn4das_i2.volunteer.controllers;

import foodrescuetn4das_i2.volunteer.dto.response.AvailabilitySlotResponse;
import foodrescuetn4das_i2.volunteer.dto.response.DriverCandidateResponse;
import foodrescuetn4das_i2.volunteer.services.AvailabilityService;
import foodrescuetn4das_i2.volunteer.services.DriverCandidateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/drivers")
@Validated
@SecurityRequirement(name = "bearerAuth")
public class DriverIntegrationController {

    private final DriverCandidateService driverCandidateService;
    private final AvailabilityService availabilityService;

    public DriverIntegrationController(
            DriverCandidateService driverCandidateService,
            AvailabilityService availabilityService
    ) {
        this.driverCandidateService = driverCandidateService;
        this.availabilityService = availabilityService;
    }

    @GetMapping("/available")
    @PreAuthorize("hasAnyRole('MS2', 'ADMIN')")
    @Operation(summary = "Find verified, currently available drivers within their travel radius")
    public List<DriverCandidateResponse> findAvailable(
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double lat,
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double lng
    ) {
        return driverCandidateService.findAvailable(lat, lng);
    }

    @PostMapping("/availability/{slotId}/book")
    @PreAuthorize("hasAnyRole('MS2', 'ADMIN')")
    @Operation(summary = "Book an availability slot for a matching pickup")
    public AvailabilitySlotResponse bookSlot(@PathVariable UUID slotId) {
        return availabilityService.book(slotId);
    }

    @PostMapping("/availability/{slotId}/release")
    @PreAuthorize("hasAnyRole('MS2', 'ADMIN')")
    @Operation(summary = "Release a booked slot when matching cancels a pickup")
    public AvailabilitySlotResponse releaseSlot(@PathVariable UUID slotId) {
        return availabilityService.release(slotId);
    }
}

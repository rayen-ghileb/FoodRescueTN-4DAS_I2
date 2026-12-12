package foodrescuetn4das_i2.volunteer.dto.response;

import java.util.List;
import java.util.UUID;

public record DriverCandidateResponse(
        UUID driverId,
        double distanceKm,
        DriverLocationResponse latestLocation,
        List<VehicleResponse> activeVehicles,
        List<AvailabilitySlotResponse> availableSlots
) {
}

package foodrescuetn4das_i2.volunteer.dto.response;

import foodrescuetn4das_i2.volunteer.entities.VerificationStatus;

import java.util.UUID;

public record DriverProfileResponse(
        UUID id,
        UUID userId,
        VerificationStatus verificationStatus,
        Integer maxTravelKm
) {
}

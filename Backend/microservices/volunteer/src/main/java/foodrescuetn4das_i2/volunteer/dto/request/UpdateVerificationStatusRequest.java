package foodrescuetn4das_i2.volunteer.dto.request;

import foodrescuetn4das_i2.volunteer.entities.VerificationStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateVerificationStatusRequest(
        @NotNull VerificationStatus verificationStatus
) {
}

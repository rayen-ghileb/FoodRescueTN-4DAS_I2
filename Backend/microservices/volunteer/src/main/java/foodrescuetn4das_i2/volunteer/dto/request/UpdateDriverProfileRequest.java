package foodrescuetn4das_i2.volunteer.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UpdateDriverProfileRequest(
        @NotNull @Positive Integer maxTravelKm
) {
}

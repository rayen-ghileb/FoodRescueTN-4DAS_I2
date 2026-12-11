package foodrescuetn4das_i2.volunteer.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateDriverReviewRequest(
        @NotNull UUID pickupId,
        @NotNull @Min(1) @Max(5) Integer score,
        String comment
) {
}

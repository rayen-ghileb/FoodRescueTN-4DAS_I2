package foodrescuetn4das_i2.volunteer.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record DriverReviewResponse(
        UUID id,
        UUID driverId,
        UUID pickupId,
        Integer score,
        String comment,
        OffsetDateTime createdAt
) {
}

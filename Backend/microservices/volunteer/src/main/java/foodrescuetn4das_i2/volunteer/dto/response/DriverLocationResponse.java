package foodrescuetn4das_i2.volunteer.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record DriverLocationResponse(
        UUID id,
        UUID driverId,
        Double latitude,
        Double longitude,
        OffsetDateTime updatedAt
) {
}

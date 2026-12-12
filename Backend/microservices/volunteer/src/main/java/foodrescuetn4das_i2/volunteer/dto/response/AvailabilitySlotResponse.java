package foodrescuetn4das_i2.volunteer.dto.response;

import foodrescuetn4das_i2.volunteer.entities.SlotStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AvailabilitySlotResponse(
        UUID id,
        UUID driverId,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        SlotStatus status
) {
}

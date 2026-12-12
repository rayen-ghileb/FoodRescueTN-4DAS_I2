package foodrescuetn4das_i2.volunteer.dto.request;

import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

public record AvailabilitySlotRequest(
        @NotNull OffsetDateTime startsAt,
        @NotNull OffsetDateTime endsAt
) {
}

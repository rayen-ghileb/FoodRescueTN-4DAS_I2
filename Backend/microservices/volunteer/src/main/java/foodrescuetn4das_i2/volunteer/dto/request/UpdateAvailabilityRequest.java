package foodrescuetn4das_i2.volunteer.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record UpdateAvailabilityRequest(
        @NotNull List<@NotNull @Valid AvailabilitySlotRequest> slots
) {
}

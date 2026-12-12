package foodrescuetn4das_i2.volunteer.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record VehicleResponse(
        UUID id,
        UUID driverId,
        String type,
        BigDecimal capacityKg,
        Boolean refrigerated,
        Boolean active
) {
}

package foodrescuetn4das_i2.volunteer.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateVehicleRequest(
        @NotBlank @Size(max = 50) String type,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) @Digits(integer = 8, fraction = 2)
        BigDecimal capacityKg,
        @NotNull Boolean refrigerated,
        @NotNull Boolean active
) {
}

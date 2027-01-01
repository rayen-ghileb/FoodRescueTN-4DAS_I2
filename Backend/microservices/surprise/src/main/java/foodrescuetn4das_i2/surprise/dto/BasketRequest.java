package foodrescuetn4das_i2.surprise.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Data needed to publish or update a surprise basket")
public record BasketRequest(

        @Schema(description = "Donation offer the basket comes from (owned by the Donation service)",
                example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        @NotNull(message = "offerId is required")
        UUID offerId,

        @Schema(description = "Food item of that offer, measured in kg", example = "0b1f6f0e-5c1d-4c7e-9f57-3f2d0b7e9a11")
        @NotBlank(message = "foodItemId is required")
        @Size(max = 64, message = "foodItemId must be at most 64 characters")
        String foodItemId,

        @Schema(description = "Kilograms of food in one basket", example = "1.5")
        @NotNull(message = "weightKg is required")
        @DecimalMin(value = "0.1", message = "weightKg must be at least 0.1")
        @DecimalMax(value = "50", message = "weightKg must be at most 50")
        @Digits(integer = 2, fraction = 3, message = "weightKg must have at most 3 decimals")
        BigDecimal weightKg,

        @Schema(example = "Bakery evening basket")
        @NotBlank(message = "name is required")
        @Size(max = 255, message = "name must be at most 255 characters")
        String name,

        @Schema(description = "Discounted price in TND", example = "7.50")
        @NotNull(message = "price is required")
        @DecimalMin(value = "0.50", message = "price must be at least 0.50 TND")
        @Digits(integer = 10, fraction = 2, message = "price must have at most 2 decimals")
        BigDecimal price,

        @Schema(description = "Number of baskets that can still be ordered", example = "10")
        @NotNull(message = "quantityAvailable is required")
        @Min(value = 0, message = "quantityAvailable cannot be negative")
        @Max(value = 1000, message = "quantityAvailable must be at most 1000")
        Integer quantityAvailable,

        @Schema(example = "Tunis")
        @Size(max = 100, message = "governorate must be at most 100 characters")
        String governorate
) {
}

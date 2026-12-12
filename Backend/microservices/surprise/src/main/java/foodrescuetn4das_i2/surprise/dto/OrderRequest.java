package foodrescuetn4das_i2.surprise.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@Schema(description = "A citizen reserves one or more baskets")
public record OrderRequest(

        @Schema(example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        @NotNull(message = "basketId is required")
        UUID basketId,

        @Schema(description = "Citizen id (owned by the User service)",
                example = "7c9e6679-7425-40de-944b-e07fc1f90ae7")
        @NotNull(message = "buyerUserId is required")
        UUID buyerUserId,

        @Schema(example = "2")
        @NotNull(message = "quantity is required")
        @Min(value = 1, message = "quantity must be at least 1")
        @Max(value = 10, message = "quantity must be at most 10 per order")
        Integer quantity
) {
}

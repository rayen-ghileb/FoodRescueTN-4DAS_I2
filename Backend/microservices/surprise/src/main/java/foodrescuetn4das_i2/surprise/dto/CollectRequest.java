package foodrescuetn4das_i2.surprise.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Pickup code shown by the citizen at the shop")
public record CollectRequest(

        @Schema(example = "K7Q2M9XA")
        @NotBlank(message = "code is required")
        String code
) {
}

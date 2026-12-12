package foodrescuetn4das_i2.surprise.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "One content line of a basket")
public record DescriptionRequest(

        @Schema(example = "BAKERY")
        @NotBlank(message = "category is required")
        @Size(max = 100, message = "category must be at most 100 characters")
        String category,

        @Schema(example = "Croissants and baguettes from today")
        @NotBlank(message = "description is required")
        @Size(max = 2000, message = "description must be at most 2000 characters")
        String description,

        @Schema(example = "Contains gluten")
        @Size(max = 1000, message = "allergenInfo must be at most 1000 characters")
        String allergenInfo
) {
}

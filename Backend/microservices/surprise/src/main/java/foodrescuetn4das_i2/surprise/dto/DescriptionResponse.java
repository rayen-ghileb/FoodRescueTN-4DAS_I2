package foodrescuetn4das_i2.surprise.dto;

import foodrescuetn4das_i2.surprise.entity.BasketDescription;

import java.util.UUID;

public record DescriptionResponse(
        UUID id,
        String category,
        String description,
        String allergenInfo
) {

    public static DescriptionResponse from(BasketDescription description) {
        return new DescriptionResponse(
                description.getId(),
                description.getCategory(),
                description.getDescription(),
                description.getAllergenInfo());
    }
}

package foodrescuetn4das_i2.surprise.dto;

import foodrescuetn4das_i2.surprise.entity.BasketStatus;
import foodrescuetn4das_i2.surprise.entity.SurpriseBasket;

import java.math.BigDecimal;
import java.util.UUID;

public record BasketResponse(
        UUID id,
        UUID offerId,
        String foodItemId,
        BigDecimal weightKg,
        String name,
        BigDecimal price,
        Integer quantityAvailable,
        String governorate,
        BasketStatus status
) {

    public static BasketResponse from(SurpriseBasket basket) {
        return new BasketResponse(
                basket.getId(),
                basket.getOfferId(),
                basket.getFoodItemId(),
                basket.getWeightKg(),
                basket.getName(),
                basket.getPrice(),
                basket.getQuantityAvailable(),
                basket.getGovernorate(),
                basket.getStatus());
    }
}

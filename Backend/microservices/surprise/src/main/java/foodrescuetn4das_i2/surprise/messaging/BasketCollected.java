package foodrescuetn4das_i2.surprise.messaging;

import foodrescuetn4das_i2.surprise.entity.BasketOrder;
import foodrescuetn4das_i2.surprise.entity.SurpriseBasket;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Read by Impact Analytics to count the food saved. */
public record BasketCollected(
        UUID eventId,
        UUID orderId,
        BigDecimal foodKg,
        String governorate,
        String donorPartnerId,
        String foodCategory,
        Instant occurredAt
) {
    public static final String ROUTING_KEY = "basket.collected";

    public static BasketCollected of(BasketOrder order) {
        SurpriseBasket basket = order.getSurpriseBasket();
        return new BasketCollected(
                UUID.randomUUID(),
                order.getId(),
                basket.getWeightKg().multiply(BigDecimal.valueOf(order.getQuantity())),
                basket.getGovernorate(),
                basket.getDonorPartnerId(),
                basket.getFoodCategory(),
                Instant.now());
    }
}

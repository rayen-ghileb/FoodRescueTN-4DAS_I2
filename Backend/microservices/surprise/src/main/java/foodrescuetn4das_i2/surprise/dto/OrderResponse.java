package foodrescuetn4das_i2.surprise.dto;

import foodrescuetn4das_i2.surprise.entity.BasketOrder;
import foodrescuetn4das_i2.surprise.entity.OrderStatus;
import foodrescuetn4das_i2.surprise.entity.PaymentStatus;
import foodrescuetn4das_i2.surprise.entity.PaymentSimulation;
import foodrescuetn4das_i2.surprise.entity.PickupCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        UUID basketId,
        String basketName,
        UUID buyerUserId,
        Integer quantity,
        BigDecimal totalPrice,
        OrderStatus status,
        String pickupCode,
        LocalDateTime pickupCodeExpiresAt,
        LocalDateTime collectedAt,
        PaymentStatus paymentStatus
) {
    /** The shop must ask the citizen for the code, so it does not see it here. */
    public OrderResponse withoutPickupCode() {
        return new OrderResponse(id, basketId, basketName, buyerUserId, quantity, totalPrice, status,
                null, pickupCodeExpiresAt, collectedAt, paymentStatus);
    }


    public static OrderResponse from(BasketOrder order) {
        PickupCode code = order.getPickupCode();
        PaymentSimulation payment = order.getPaymentSimulation();
        return new OrderResponse(
                order.getId(),
                order.getSurpriseBasket().getId(),
                order.getSurpriseBasket().getName(),
                order.getBuyerUserId(),
                order.getQuantity(),
                order.getTotalPrice(),
                order.getStatus(),
                code == null ? null : code.getCode(),
                code == null ? null : code.getExpiresAt(),
                code == null ? null : code.getRedeemedAt(),
                payment == null ? null : payment.getStatus());
    }
}

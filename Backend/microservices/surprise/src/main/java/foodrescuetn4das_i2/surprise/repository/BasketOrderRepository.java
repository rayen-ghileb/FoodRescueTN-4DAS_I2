package foodrescuetn4das_i2.surprise.repository;

import foodrescuetn4das_i2.surprise.entity.BasketOrder;
import foodrescuetn4das_i2.surprise.entity.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface BasketOrderRepository extends JpaRepository<BasketOrder, UUID> {

    List<BasketOrder> findByBuyerUserId(UUID buyerUserId);

    List<BasketOrder> findBySurpriseBasketId(UUID basketId);

    List<BasketOrder> findByBuyerUserIdAndSurpriseBasketId(UUID buyerUserId, UUID basketId);

    boolean existsBySurpriseBasketId(UUID basketId);

    boolean existsBySurpriseBasketIdAndStatusIn(UUID basketId, Collection<OrderStatus> statuses);
}

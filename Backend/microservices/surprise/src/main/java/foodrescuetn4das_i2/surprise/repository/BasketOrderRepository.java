package foodrescuetn4das_i2.surprise.repository;

import foodrescuetn4das_i2.surprise.entity.BasketOrder;
import foodrescuetn4das_i2.surprise.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BasketOrderRepository extends JpaRepository<BasketOrder, UUID> {

    List<BasketOrder> findByBuyerUserId(UUID buyerUserId);

    List<BasketOrder> findBySurpriseBasketId(UUID basketId);

    List<BasketOrder> findByBuyerUserIdAndSurpriseBasketId(UUID buyerUserId, UUID basketId);

    // The reservation is a remote call: two requests on the same order must not both do it.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from BasketOrder o where o.id = :id")
    Optional<BasketOrder> findByIdForUpdate(@Param("id") UUID id);

    boolean existsBySurpriseBasketId(UUID basketId);

    boolean existsBySurpriseBasketIdAndStatusIn(UUID basketId, Collection<OrderStatus> statuses);
}

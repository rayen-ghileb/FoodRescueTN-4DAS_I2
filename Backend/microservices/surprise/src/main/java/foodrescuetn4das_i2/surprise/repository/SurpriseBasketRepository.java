package foodrescuetn4das_i2.surprise.repository;

import foodrescuetn4das_i2.surprise.entity.BasketStatus;
import foodrescuetn4das_i2.surprise.entity.SurpriseBasket;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SurpriseBasketRepository extends JpaRepository<SurpriseBasket, UUID> {

    List<SurpriseBasket> findByStatus(BasketStatus status);

    List<SurpriseBasket> findByGovernorateIgnoreCase(String governorate);

    List<SurpriseBasket> findByGovernorateIgnoreCaseAndStatus(String governorate, BasketStatus status);

    // Locks the basket row until the transaction ends, so two buyers cannot take the same stock.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from SurpriseBasket b where b.id = :id")
    Optional<SurpriseBasket> findByIdForUpdate(@Param("id") UUID id);
}

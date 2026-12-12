package foodrescuetn4das_i2.surprise.repository;

import foodrescuetn4das_i2.surprise.entity.BasketDescription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BasketDescriptionRepository extends JpaRepository<BasketDescription, UUID> {

    List<BasketDescription> findBySurpriseBasketId(UUID basketId);

    Optional<BasketDescription> findByIdAndSurpriseBasketId(UUID id, UUID basketId);

    void deleteBySurpriseBasketId(UUID basketId);
}

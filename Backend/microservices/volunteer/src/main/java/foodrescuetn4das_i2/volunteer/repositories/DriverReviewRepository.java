package foodrescuetn4das_i2.volunteer.repositories;

import foodrescuetn4das_i2.volunteer.entities.DriverReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DriverReviewRepository extends JpaRepository<DriverReview, UUID> {

    boolean existsByPickupIdAndReviewerUserId(UUID pickupId, UUID reviewerUserId);

    List<DriverReview> findAllByDriverIdOrderByCreatedAtDescIdDesc(UUID driverId);
}

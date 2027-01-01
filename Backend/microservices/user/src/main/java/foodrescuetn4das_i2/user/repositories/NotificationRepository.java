package foodrescuetn4das_i2.user.repositories;

import foodrescuetn4das_i2.user.entities.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUser_KeycloakIdOrderByCreatedAtDesc(String keycloakId);
    Optional<Notification> findByIdAndUser_KeycloakId(Long id, String keycloakId);
    boolean existsBySourceEventIdAndUser_Id(UUID sourceEventId, Long userId);
    void deleteByUser_Id(Long userId);
}

package foodrescuetn4das_i2.user.repositories;

import foodrescuetn4das_i2.user.entities.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
    Optional<UserProfile> findByEmail(String email);
    boolean existsByKeycloakId(String keycloakId);
    Optional<UserProfile> findByKeycloakId(String keycloakId);
    List<UserProfile> findByPartnerIdIn(Collection<Long> partnerIds);
}

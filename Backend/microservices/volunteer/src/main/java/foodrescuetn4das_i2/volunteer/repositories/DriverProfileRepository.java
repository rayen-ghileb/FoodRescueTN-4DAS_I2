package foodrescuetn4das_i2.volunteer.repositories;

import foodrescuetn4das_i2.volunteer.entities.DriverProfile;
import foodrescuetn4das_i2.volunteer.entities.SlotStatus;
import foodrescuetn4das_i2.volunteer.entities.VerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DriverProfileRepository extends JpaRepository<DriverProfile, UUID> {

    Optional<DriverProfile> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    List<DriverProfile> findAllByOrderByIdAsc();

    @Query("""
            select d from DriverProfile d
            where d.verificationStatus = :verificationStatus
              and exists (
                  select v.id from Vehicle v
                  where v.driver = d and v.active = true
              )
              and exists (
                  select s.id from AvailabilitySlot s
                  where s.driver = d
                  and s.status = :slotStatus
                    and s.startsAt <= :now
                    and s.endsAt > :now
              )
            order by d.id
            """)
    List<DriverProfile> findAvailableCandidates(
            @Param("verificationStatus") VerificationStatus verificationStatus,
            @Param("slotStatus") SlotStatus slotStatus,
            @Param("now") OffsetDateTime now
    );
}

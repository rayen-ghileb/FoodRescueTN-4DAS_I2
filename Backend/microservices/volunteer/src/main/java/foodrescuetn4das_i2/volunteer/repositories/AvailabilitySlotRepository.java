package foodrescuetn4das_i2.volunteer.repositories;

import foodrescuetn4das_i2.volunteer.entities.AvailabilitySlot;
import foodrescuetn4das_i2.volunteer.entities.SlotStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AvailabilitySlotRepository extends JpaRepository<AvailabilitySlot, UUID> {

    List<AvailabilitySlot> findAllByDriverIdOrderByStartsAtAsc(UUID driverId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AvailabilitySlot s where s.driver.id = :driverId order by s.startsAt")
    List<AvailabilitySlot> findAllByDriverIdForUpdate(@Param("driverId") UUID driverId);

    List<AvailabilitySlot> findAllByDriverIdAndStatusOrderByStartsAtAsc(UUID driverId, SlotStatus status);

    List<AvailabilitySlot> findAllByDriverIdAndStatusAndStartsAtLessThanEqualAndEndsAtAfterOrderByStartsAtAsc(
            UUID driverId,
            SlotStatus status,
            java.time.OffsetDateTime startsAt,
            java.time.OffsetDateTime endsAt
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AvailabilitySlot s where s.id = :slotId")
    Optional<AvailabilitySlot> findByIdForUpdate(@Param("slotId") UUID slotId);

    boolean existsByDriverIdAndStatus(UUID driverId, SlotStatus status);
}

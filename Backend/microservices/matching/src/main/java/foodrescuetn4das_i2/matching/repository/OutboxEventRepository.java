package foodrescuetn4das_i2.matching.repository;
import foodrescuetn4das_i2.matching.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.UUID;
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    // SKIP LOCKED: a second instance of the service takes other rows instead of waiting.
    @Query(value = """
        SELECT * FROM matching_outbox WHERE published = false
        ORDER BY created_at LIMIT 50 FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    List<OutboxEvent> lockPending();
}

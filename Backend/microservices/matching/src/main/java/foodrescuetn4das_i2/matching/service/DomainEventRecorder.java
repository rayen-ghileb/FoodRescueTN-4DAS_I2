package foodrescuetn4das_i2.matching.service;

import foodrescuetn4das_i2.matching.entity.OutboxEvent;
import foodrescuetn4das_i2.matching.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class DomainEventRecorder {
    private final OutboxEventRepository repository;
    private final JsonMapper json;

    public DomainEventRecorder(OutboxEventRepository repository, JsonMapper json) {
        this.repository = repository;
        this.json = json;
    }

    /** Every event carries an eventId (consumers ignore duplicates) and the time it happened. */
    public void record(String eventType, UUID aggregateId, Map<String, Object> data) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID());
        payload.putAll(data);
        payload.put("occurredAt", Instant.now().toString());

        OutboxEvent event = new OutboxEvent();
        event.setEventType(eventType);
        event.setAggregateId(aggregateId);
        event.setPayload(json.writeValueAsString(payload));
        event.setCreatedAt(LocalDateTime.now());
        event.setPublished(false);
        repository.save(event);
    }
}

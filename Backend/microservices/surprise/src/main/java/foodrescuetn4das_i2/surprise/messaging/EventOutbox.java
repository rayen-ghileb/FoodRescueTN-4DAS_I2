package foodrescuetn4das_i2.surprise.messaging;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Saves the event in the same transaction as the order. If RabbitMQ is down the citizen still
 * collects the basket, and {@link OutboxPublisher} sends the event later.
 */
@Component
public class EventOutbox {

    private final OutboxEventRepository repository;
    private final JsonMapper json;

    public EventOutbox(OutboxEventRepository repository, JsonMapper json) {
        this.repository = repository;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void add(BasketCollected event) {
        repository.save(new OutboxEvent(event.eventId(), BasketCollected.ROUTING_KEY,
                json.writeValueAsString(event)));
    }
}

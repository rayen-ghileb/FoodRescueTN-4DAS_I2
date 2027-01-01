package foodrescuetn4das_i2.matching.messaging;

import foodrescuetn4das_i2.matching.entity.OutboxEvent;
import foodrescuetn4das_i2.matching.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Sends the recorded events to RabbitMQ. They were saved in the same transaction as the pickup, so a
 * delivery is never lost: if RabbitMQ is down they wait here.
 */
@Component
@ConditionalOnProperty(name = "matching.events.enabled", matchIfMissing = true)
public class OutboxPublisher {
    private static final Logger LOG = LoggerFactory.getLogger(OutboxPublisher.class);
    private final OutboxEventRepository repository;
    private final RabbitTemplate rabbit;

    public OutboxPublisher(OutboxEventRepository repository, RabbitTemplate rabbit) {
        this.repository = repository;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelay = 2000)
    @Transactional
    public void publishPending() {
        List<OutboxEvent> events = repository.lockPending();
        if (events.isEmpty()) return;
        try {
            rabbit.invoke(channel -> {
                events.forEach(event -> channel.send(RabbitConfig.EXCHANGE, routingKey(event.getEventType()),
                        MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                                .setContentType("application/json").build()));
                channel.waitForConfirmsOrDie(5_000);
                return null;
            });
            events.forEach(event -> event.setPublished(true));
            LOG.info("{} event(s) sent", events.size());
        } catch (AmqpException e) {
            LOG.warn("RabbitMQ is not available, {} event(s) waiting: {}", events.size(), e.getMessage());
        }
    }

    /** DeliveryCompleted becomes delivery.completed. */
    static String routingKey(String eventType) {
        return eventType.replaceAll("(?<=[a-z])(?=[A-Z])", ".").toLowerCase(Locale.ROOT);
    }
}

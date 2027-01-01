package foodrescuetn4das_i2.surprise.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Sends the waiting events to RabbitMQ and marks them only once the broker confirmed them. */
@Component
@ConditionalOnProperty(name = "surprise.events.enabled", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final long CONFIRM_TIMEOUT_MS = 5_000;

    private final OutboxEventRepository repository;
    private final RabbitTemplate rabbit;

    public OutboxPublisher(OutboxEventRepository repository, RabbitTemplate rabbit) {
        this.repository = repository;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "${surprise.events.delay-ms:2000}")
    @Transactional
    public void publishPending() {
        List<OutboxEvent> events = repository.lockPending();
        if (events.isEmpty()) {
            return;
        }
        try {
            rabbit.invoke(channel -> {
                events.forEach(event -> channel.send(RabbitConfig.EXCHANGE, event.getRoutingKey(),
                        MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                                .setMessageId(event.getId().toString())
                                .build()));
                channel.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MS);
                return null;
            });
            events.forEach(OutboxEvent::markPublished);
            log.info("{} event(s) sent", events.size());
        } catch (AmqpException exception) {
            log.warn("RabbitMQ is not available, {} event(s) waiting: {}", events.size(), exception.getMessage());
        }
    }
}

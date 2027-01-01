package foodrescuetn4das_i2.user.messaging;

import foodrescuetn4das_i2.user.config.RabbitConfig;
import foodrescuetn4das_i2.user.services.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Turns the events of Matching & Pickup into notifications. */
@Component
@RequiredArgsConstructor
public class NotificationListener {
    private final NotificationService service;
    private final JsonMapper json;

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void receive(Message message) {
        switch (message.getMessageProperties().getReceivedRoutingKey()) {
            case RabbitConfig.MATCH_CONFIRMED ->
                    service.matchConfirmed(json.readValue(message.getBody(), MatchConfirmed.class));
            case RabbitConfig.DRIVER_ASSIGNED ->
                    service.driverAssigned(json.readValue(message.getBody(), DriverAssigned.class));
            default -> throw new IllegalArgumentException("Unexpected event");
        }
    }
}

package foodrescuetn4das_i2.matching.messaging;

import foodrescuetn4das_i2.matching.service.MatchingService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OfferPublishedListener {
    private final MatchingService service;
    private final JsonMapper json;

    public OfferPublishedListener(MatchingService service, JsonMapper json) {
        this.service = service;
        this.json = json;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void receive(Message message) {
        OfferPublished event = json.readValue(message.getBody(), OfferPublished.class);
        service.proposeMatch(event.offerId());
    }
}

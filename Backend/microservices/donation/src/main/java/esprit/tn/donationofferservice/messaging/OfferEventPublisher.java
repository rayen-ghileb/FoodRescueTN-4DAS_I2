package esprit.tn.donationofferservice.messaging;

import esprit.tn.donationofferservice.model.DonationOffer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/** Tells Matching & Pickup that a new offer is waiting for an association. */
@Component
@RequiredArgsConstructor
@Slf4j
public class OfferEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void published(DonationOffer offer) {
        OfferPublished event = new OfferPublished(
                UUID.randomUUID(), offer.getId(), offer.getDonorPartnerId(), Instant.now());
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, "offer.published", event);
        } catch (AmqpException e) {
            // The offer stays visible: an association can still ask for it with POST /api/matches.
            log.warn("RabbitMQ is not available, no automatic matching for offer {}", offer.getId());
        }
    }
}

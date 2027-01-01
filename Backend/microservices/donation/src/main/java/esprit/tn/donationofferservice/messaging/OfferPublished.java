package esprit.tn.donationofferservice.messaging;

import java.time.Instant;
import java.util.UUID;

public record OfferPublished(UUID eventId, String offerId, String donorPartnerId, Instant occurredAt) {}

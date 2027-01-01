package foodrescuetn4das_i2.matching.messaging;

import java.util.UUID;

public record OfferPublished(UUID eventId, UUID offerId, String donorPartnerId) {}

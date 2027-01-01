package foodrescuetn4das_i2.user.messaging;

import java.math.BigDecimal;
import java.util.UUID;

public record MatchConfirmed(UUID eventId, UUID matchId, String associationId, String donorPartnerId,
                             BigDecimal quantityKg, String scheduledAt) {}

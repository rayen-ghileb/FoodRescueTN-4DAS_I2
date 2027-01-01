package foodrescuetn4das_i2.user.messaging;

import java.util.UUID;

public record DriverAssigned(UUID eventId, UUID pickupId, String driverUserId, String scheduledAt) {}

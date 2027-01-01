package foodrescuetn4das_i2.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import foodrescuetn4das_i2.user.entities.Notification;
import java.time.Instant;

public record NotificationResponse(Long id, String title, String message, Instant createdAt,
                                   @JsonProperty("read") boolean read) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getTitle(), notification.getMessage(),
                notification.getCreatedAt(), notification.getReadAt() != null);
    }
}

package foodrescuetn4das_i2.user.services;

import foodrescuetn4das_i2.user.dto.NotificationResponse;
import foodrescuetn4das_i2.user.entities.Notification;
import foodrescuetn4das_i2.user.entities.UserProfile;
import foodrescuetn4das_i2.user.messaging.DriverAssigned;
import foodrescuetn4das_i2.user.messaging.MatchConfirmed;
import foodrescuetn4das_i2.user.repositories.NotificationRepository;
import foodrescuetn4das_i2.user.repositories.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {
    private final NotificationRepository notifications;
    private final UserProfileRepository users;

    @Transactional(readOnly = true)
    public List<NotificationResponse> findMine(String keycloakId) {
        return notifications.findByUser_KeycloakIdOrderByCreatedAtDesc(keycloakId).stream()
                .map(NotificationResponse::from).toList();
    }

    public NotificationResponse markRead(Long id, String keycloakId) {
        // Someone else's notification is "not found", so its existence is not revealed.
        Notification notification = notifications.findByIdAndUser_KeycloakId(id, keycloakId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (notification.getReadAt() == null) notification.setReadAt(Instant.now());
        return NotificationResponse.from(notification);
    }

    public void matchConfirmed(MatchConfirmed event) {
        List<Long> partnerIds = Stream.of(event.associationId(), event.donorPartnerId())
                .filter(Objects::nonNull).filter(id -> id.matches("\\d+")).map(Long::valueOf).toList();
        for (UserProfile user : users.findByPartnerIdIn(partnerIds)) {
            notify(user, event.eventId(), "Donation confirmed",
                    event.quantityKg().toPlainString() + " kg will be picked up on " + event.scheduledAt());
        }
    }

    public void driverAssigned(DriverAssigned event) {
        users.findByKeycloakId(event.driverUserId()).ifPresent(driver ->
                notify(driver, event.eventId(), "New pickup",
                        "Pickup " + event.pickupId() + " is assigned to you for " + event.scheduledAt()));
    }

    private void notify(UserProfile user, UUID eventId, String title, String message) {
        if (notifications.existsBySourceEventIdAndUser_Id(eventId, user.getId())) return;
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setSourceEventId(eventId);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setCreatedAt(Instant.now());
        notifications.save(notification);
    }
}

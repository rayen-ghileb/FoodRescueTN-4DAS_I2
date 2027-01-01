package foodrescuetn4das_i2.user.dto;

import foodrescuetn4das_i2.user.entities.Role;
import foodrescuetn4das_i2.user.entities.UserProfile;
import java.time.Instant;

public record UserResponse(Long id, String keycloakId, String email, String fullName, String phone, Role role,
                           Long partnerId, boolean notifyEmail, boolean notifyPush, Instant createdAt) {
    public static UserResponse from(UserProfile user) {
        return new UserResponse(user.getId(), user.getKeycloakId(), user.getEmail(), user.getFullName(),
                user.getPhone(), user.getRole(), user.getPartnerId(), user.isNotifyEmail(), user.isNotifyPush(),
                user.getCreatedAt());
    }
}

package foodrescuetn4das_i2.user.entities;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_profile")
@Getter @Setter
public class UserProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long id;

    // Placeholder until Keycloak is connected
    @Column(unique = true, nullable = false, updatable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String keycloakId;

    @NotBlank @Email
    @Column(unique = true, nullable = false)
    private String email;

    @NotBlank
    private String fullName;

    private String phone;

    @NotNull @Enumerated(EnumType.STRING)
    private Role role;

    private boolean notifyEmail;
    private boolean notifyPush;

    @Column(updatable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        keycloakId = UUID.randomUUID().toString();
        createdAt = Instant.now();
    }
}

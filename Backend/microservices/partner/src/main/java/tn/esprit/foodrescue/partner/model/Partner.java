package tn.esprit.foodrescue.partner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "partners")
@Getter
@Setter
@NoArgsConstructor
public class Partner {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Id of the account in the User & Auth microservice (optional link). */
    private Long userId;

    /** Keycloak user id of whoever registered the partner. */
    private String ownerId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PartnerRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PartnerCategory category;

    @Column(nullable = false, unique = true)
    private String email;

    private String phone;
    private String address;
    private String city;
    private String governorate;

    /** Registre de commerce / matricule fiscal / association registration number. */
    @Column(nullable = false, unique = true)
    private String registrationNumber;

    private String contactPerson;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PartnerStatus status = PartnerStatus.PENDING;

    private String statusReason;

    // ---- trust data ----
    private int trustScore;
    private int completedTransactions;
    private int cancelledTransactions;
    private int reportsCount;

    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

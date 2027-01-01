package tn.esprit.foodrescue.partner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "partner_reviews",
        uniqueConstraints = @UniqueConstraint(columnNames = {"partner_id", "reviewerId"}))
@Getter
@Setter
@NoArgsConstructor
public class PartnerReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "partner_id")
    private Partner partner;

    /** Id of the user (from User & Auth service) who wrote the review. */
    @Column(nullable = false)
    private Long reviewerId;

    @Column(nullable = false)
    private int rating; // 1..5

    @Column(length = 1000)
    private String comment;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}

package tn.esprit.foodrescue.partner.dto;

import java.time.LocalDateTime;

public record ReviewResponse(Long id, Long reviewerId, int rating, String comment, LocalDateTime createdAt) {
}

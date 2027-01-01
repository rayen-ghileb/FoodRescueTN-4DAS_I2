package tn.esprit.foodrescue.partner.dto;

import tn.esprit.foodrescue.partner.model.*;

import java.time.LocalDateTime;

public record PartnerResponse(
        Long id, Long userId, String name, PartnerRole role, PartnerCategory category,
        String email, String phone, String address, String city, String governorate,
        String registrationNumber, String contactPerson, String description,
        PartnerStatus status, String statusReason,
        int trustScore, TrustLevel trustLevel,
        LocalDateTime verifiedAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
}

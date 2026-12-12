package com.foodrescue.partner.dto;

import com.foodrescue.partner.model.Partner;
import com.foodrescue.partner.model.PartnerStatus;
import com.foodrescue.partner.model.PartnerType;

import java.time.LocalDateTime;

public record PartnerResponse(
        Long id,
        String name,
        PartnerType type,
        String email,
        String phone,
        String address,
        String governorate,
        String registrationNumber,
        PartnerStatus status,
        String statusReason,
        int trustScore,
        String trustLevel,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime verifiedAt
) {
    public static PartnerResponse from(Partner p) {
        return new PartnerResponse(
                p.getId(), p.getName(), p.getType(), p.getEmail(), p.getPhone(),
                p.getAddress(), p.getGovernorate(), p.getRegistrationNumber(),
                p.getStatus(), p.getStatusReason(), p.getTrustScore(),
                trustLevel(p.getTrustScore()),
                p.getCreatedAt(), p.getUpdatedAt(), p.getVerifiedAt());
    }

    public static String trustLevel(int score) {
        if (score >= 70) return "HIGH";
        if (score >= 40) return "MEDIUM";
        return "LOW";
    }
}

package com.foodrescue.partner.dto;

import com.foodrescue.partner.model.PartnerStatus;

/** Used by other microservices (Offer, Matching...) to check a partner before acting. */
public record EligibilityResponse(
        Long partnerId,
        boolean eligible,
        PartnerStatus status,
        int trustScore,
        String message
) {}

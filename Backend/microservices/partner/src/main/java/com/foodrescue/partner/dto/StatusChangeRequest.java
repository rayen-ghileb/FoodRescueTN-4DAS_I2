package com.foodrescue.partner.dto;

import com.foodrescue.partner.model.PartnerStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusChangeRequest(
        @NotNull PartnerStatus status,
        @Size(max = 255) String reason
) {}

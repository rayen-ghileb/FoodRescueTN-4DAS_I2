package com.foodrescue.partner.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record TrustScoreRequest(
        @Min(0) @Max(100) int score
) {}

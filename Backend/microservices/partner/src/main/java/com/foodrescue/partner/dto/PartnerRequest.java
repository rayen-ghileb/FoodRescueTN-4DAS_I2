package com.foodrescue.partner.dto;

import com.foodrescue.partner.model.PartnerType;
import jakarta.validation.constraints.*;

public record PartnerRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull PartnerType type,
        @NotBlank @Email String email,
        @Pattern(regexp = "^\\+?[0-9 ]{8,15}$", message = "must be a valid phone number") String phone,
        @NotBlank @Size(max = 255) String address,
        @NotBlank @Size(max = 50) String governorate,
        @NotBlank @Size(max = 30) String registrationNumber
) {}

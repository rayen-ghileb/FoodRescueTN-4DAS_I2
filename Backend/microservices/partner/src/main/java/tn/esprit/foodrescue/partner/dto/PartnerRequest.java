package tn.esprit.foodrescue.partner.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tn.esprit.foodrescue.partner.model.PartnerCategory;
import tn.esprit.foodrescue.partner.model.PartnerRole;

public record PartnerRequest(
        Long userId,
        @NotBlank @Size(max = 150) String name,
        @NotNull PartnerRole role,
        @NotNull PartnerCategory category,
        @NotBlank @Email String email,
        @Pattern(regexp = "^\\+?[0-9 ]{8,15}$", message = "invalid phone number") String phone,
        @NotBlank String address,
        @NotBlank String city,
        String governorate,
        @NotBlank String registrationNumber,
        String contactPerson,
        @Size(max = 1000) String description) {
}

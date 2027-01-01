package tn.esprit.foodrescue.partner.dto;

import jakarta.validation.constraints.NotBlank;

public record StatusChangeRequest(@NotBlank String reason) {
}

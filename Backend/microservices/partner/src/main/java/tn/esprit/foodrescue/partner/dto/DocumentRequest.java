package tn.esprit.foodrescue.partner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.esprit.foodrescue.partner.model.DocumentType;

public record DocumentRequest(@NotNull DocumentType type, @NotBlank String fileName, String fileUrl) {
}

package tn.esprit.foodrescue.partner.dto;

import tn.esprit.foodrescue.partner.model.DocumentType;

import java.time.LocalDateTime;

public record DocumentResponse(Long id, DocumentType type, String fileName, String fileUrl, LocalDateTime uploadedAt) {
}

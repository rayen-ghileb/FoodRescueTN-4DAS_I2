package esprit.tn.donationofferservice.dto;

import jakarta.validation.constraints.NotBlank;

public record PhotoRequest(@NotBlank String fileUrl) {}
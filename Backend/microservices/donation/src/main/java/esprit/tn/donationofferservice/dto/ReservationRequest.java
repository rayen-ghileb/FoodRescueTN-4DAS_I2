package esprit.tn.donationofferservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ReservationRequest(
        @NotBlank String foodItemId,
        @NotNull @Positive BigDecimal quantity,
        @NotBlank String sourceType,
        @NotBlank String sourceId
) {}
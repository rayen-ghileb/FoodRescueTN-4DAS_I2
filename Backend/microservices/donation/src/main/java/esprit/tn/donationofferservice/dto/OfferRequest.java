package esprit.tn.donationofferservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OfferRequest(
        @NotBlank String donorPartnerId,
        @NotNull Instant pickupWindowStart,
        @NotNull Instant pickupWindowEnd,
        @NotNull @Valid Location pickupLocation,
        @NotEmpty List<@Valid Item> items
) {
    public record Location(
            @NotBlank String address,
            @NotNull Double latitude,
            @NotNull Double longitude
    ) {}

    public record Item(
            @NotBlank String name,
            @NotBlank String category,
            @NotNull @Positive BigDecimal quantity,
            @NotBlank String unit,
            @NotNull Instant expiresAt
    ) {}
}
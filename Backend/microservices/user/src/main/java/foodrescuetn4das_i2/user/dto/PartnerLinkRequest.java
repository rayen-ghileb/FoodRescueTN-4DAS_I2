package foodrescuetn4das_i2.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Partner of Partner Registry that this user represents. */
public record PartnerLinkRequest(@NotNull @Positive Long partnerId) {}

package tn.esprit.foodrescue.partner.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.foodrescue.partner.model.TrustEventType;

public record TrustEventRequest(@NotNull TrustEventType type) {
}

package tn.esprit.foodrescue.partner.dto;

import tn.esprit.foodrescue.partner.model.PartnerStatus;
import tn.esprit.foodrescue.partner.model.TrustLevel;

public record TrustResponse(
        Long partnerId, PartnerStatus status, int trustScore, TrustLevel trustLevel,
        Double averageRating, long reviewsCount,
        int completedTransactions, int cancelledTransactions, int reportsCount,
        boolean eligibleForMatching) {
}

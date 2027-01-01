package tn.esprit.foodrescue.partner.dto;

public record StatsResponse(
        long total, long pending, long verified, long rejected, long suspended,
        long donors, long beneficiaries, double averageTrustScore) {
}

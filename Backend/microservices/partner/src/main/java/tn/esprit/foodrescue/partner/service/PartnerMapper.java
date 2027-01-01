package tn.esprit.foodrescue.partner.service;

import tn.esprit.foodrescue.partner.dto.*;
import tn.esprit.foodrescue.partner.model.*;

public final class PartnerMapper {

    private PartnerMapper() {
    }

    public static void apply(PartnerRequest r, Partner p) {
        p.setUserId(r.userId());
        p.setName(r.name().trim());
        p.setRole(r.role());
        p.setCategory(r.category());
        p.setEmail(r.email().trim().toLowerCase());
        p.setPhone(r.phone());
        p.setAddress(r.address());
        p.setCity(r.city());
        p.setGovernorate(r.governorate());
        p.setRegistrationNumber(r.registrationNumber().trim());
        p.setContactPerson(r.contactPerson());
        p.setDescription(r.description());
    }

    public static TrustLevel level(int score) {
        if (score >= 70) return TrustLevel.HIGH;
        if (score >= 40) return TrustLevel.MEDIUM;
        return TrustLevel.LOW;
    }

    public static PartnerResponse toResponse(Partner p) {
        return new PartnerResponse(p.getId(), p.getUserId(), p.getName(), p.getRole(), p.getCategory(),
                p.getEmail(), p.getPhone(), p.getAddress(), p.getCity(), p.getGovernorate(),
                p.getRegistrationNumber(), p.getContactPerson(), p.getDescription(),
                p.getStatus(), p.getStatusReason(), p.getTrustScore(), level(p.getTrustScore()),
                p.getVerifiedAt(), p.getCreatedAt(), p.getUpdatedAt());
    }

    public static DocumentResponse toResponse(PartnerDocument d) {
        return new DocumentResponse(d.getId(), d.getType(), d.getFileName(), d.getFileUrl(), d.getUploadedAt());
    }

    public static ReviewResponse toResponse(PartnerReview r) {
        return new ReviewResponse(r.getId(), r.getReviewerId(), r.getRating(), r.getComment(), r.getCreatedAt());
    }
}

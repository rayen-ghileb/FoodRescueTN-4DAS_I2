package tn.esprit.foodrescue.partner.service;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.foodrescue.partner.dto.*;
import tn.esprit.foodrescue.partner.exception.BusinessException;
import tn.esprit.foodrescue.partner.exception.ResourceNotFoundException;
import tn.esprit.foodrescue.partner.model.*;
import tn.esprit.foodrescue.partner.repository.DocumentRepository;
import tn.esprit.foodrescue.partner.repository.PartnerRepository;
import tn.esprit.foodrescue.partner.repository.ReviewRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static tn.esprit.foodrescue.partner.service.PartnerMapper.toResponse;

@Service
@Transactional
public class PartnerService {

    /** A verified partner is auto-suspended once it collects this many reports. */
    static final int AUTO_SUSPEND_REPORTS = 5;
    /** Minimum trust score for a partner to be proposed by the Matching service. */
    static final int MATCHING_MIN_SCORE = 40;

    private final PartnerRepository partners;
    private final DocumentRepository documents;
    private final ReviewRepository reviews;

    public PartnerService(PartnerRepository partners, DocumentRepository documents, ReviewRepository reviews) {
        this.partners = partners;
        this.documents = documents;
        this.reviews = reviews;
    }

    // ------------------------------------------------------------ CRUD

    public PartnerResponse register(PartnerRequest request) {
        if (partners.existsByEmailIgnoreCase(request.email())) {
            throw new BusinessException("A partner with this email already exists");
        }
        if (partners.existsByRegistrationNumber(request.registrationNumber().trim())) {
            throw new BusinessException("A partner with this registration number already exists");
        }
        Partner p = new Partner();
        PartnerMapper.apply(request, p);
        p.setStatus(PartnerStatus.PENDING);
        recalculateTrust(p);
        return toResponse(partners.save(p));
    }

    @Transactional(readOnly = true)
    public PartnerResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional(readOnly = true)
    public Page<PartnerResponse> search(PartnerStatus status, PartnerRole role, PartnerCategory category,
                                        String city, String q, Pageable pageable) {
        Specification<Partner> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (status != null) ps.add(cb.equal(root.get("status"), status));
            if (role != null) ps.add(cb.equal(root.get("role"), role));
            if (category != null) ps.add(cb.equal(root.get("category"), category));
            if (city != null && !city.isBlank())
                ps.add(cb.equal(cb.lower(root.get("city")), city.trim().toLowerCase()));
            if (q != null && !q.isBlank())
                ps.add(cb.like(cb.lower(root.get("name")), "%" + q.trim().toLowerCase() + "%"));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        return partners.findAll(spec, pageable).map(PartnerMapper::toResponse);
    }

    public PartnerResponse update(Long id, PartnerRequest request) {
        Partner p = find(id);
        if (partners.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw new BusinessException("A partner with this email already exists");
        }
        if (partners.existsByRegistrationNumberAndIdNot(request.registrationNumber().trim(), id)) {
            throw new BusinessException("A partner with this registration number already exists");
        }
        PartnerMapper.apply(request, p);
        return toResponse(partners.save(p));
    }

    public void delete(Long id) {
        Partner p = find(id);
        reviews.deleteByPartnerId(id);
        documents.deleteByPartnerId(id);
        partners.delete(p);
    }

    // ------------------------------------------------------------ Verification workflow

    public PartnerResponse verify(Long id) {
        Partner p = find(id);
        if (p.getStatus() != PartnerStatus.PENDING) {
            throw new BusinessException("Only PENDING partners can be verified (current: " + p.getStatus() + ")");
        }
        if (documents.countByPartnerId(id) == 0) {
            throw new BusinessException("At least one supporting document is required before verification");
        }
        p.setStatus(PartnerStatus.VERIFIED);
        p.setStatusReason(null);
        p.setVerifiedAt(LocalDateTime.now());
        recalculateTrust(p);
        return toResponse(partners.save(p));
    }

    public PartnerResponse reject(Long id, String reason) {
        Partner p = find(id);
        if (p.getStatus() != PartnerStatus.PENDING) {
            throw new BusinessException("Only PENDING partners can be rejected (current: " + p.getStatus() + ")");
        }
        p.setStatus(PartnerStatus.REJECTED);
        p.setStatusReason(reason);
        recalculateTrust(p);
        return toResponse(partners.save(p));
    }

    public PartnerResponse suspend(Long id, String reason) {
        Partner p = find(id);
        if (p.getStatus() != PartnerStatus.VERIFIED) {
            throw new BusinessException("Only VERIFIED partners can be suspended (current: " + p.getStatus() + ")");
        }
        p.setStatus(PartnerStatus.SUSPENDED);
        p.setStatusReason(reason);
        recalculateTrust(p);
        return toResponse(partners.save(p));
    }

    public PartnerResponse reactivate(Long id) {
        Partner p = find(id);
        if (p.getStatus() != PartnerStatus.SUSPENDED) {
            throw new BusinessException("Only SUSPENDED partners can be reactivated (current: " + p.getStatus() + ")");
        }
        p.setStatus(PartnerStatus.VERIFIED);
        p.setStatusReason(null);
        p.setReportsCount(0);
        recalculateTrust(p);
        return toResponse(partners.save(p));
    }

    // ------------------------------------------------------------ Documents

    public DocumentResponse addDocument(Long partnerId, DocumentRequest request) {
        Partner p = find(partnerId);
        PartnerDocument d = new PartnerDocument();
        d.setPartner(p);
        d.setType(request.type());
        d.setFileName(request.fileName());
        d.setFileUrl(request.fileUrl());
        return toResponse(documents.save(d));
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> listDocuments(Long partnerId) {
        find(partnerId);
        return documents.findByPartnerIdOrderByUploadedAtDesc(partnerId).stream()
                .map(PartnerMapper::toResponse).toList();
    }

    public void deleteDocument(Long partnerId, Long documentId) {
        PartnerDocument d = documents.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document " + documentId + " not found"));
        if (!d.getPartner().getId().equals(partnerId)) {
            throw new BusinessException("Document does not belong to this partner");
        }
        documents.delete(d);
    }

    // ------------------------------------------------------------ Reviews

    public ReviewResponse addReview(Long partnerId, ReviewRequest request) {
        Partner p = find(partnerId);
        if (p.getStatus() != PartnerStatus.VERIFIED) {
            throw new BusinessException("Only VERIFIED partners can be reviewed");
        }
        if (reviews.existsByPartnerIdAndReviewerId(partnerId, request.reviewerId())) {
            throw new BusinessException("This user already reviewed this partner");
        }
        PartnerReview r = new PartnerReview();
        r.setPartner(p);
        r.setReviewerId(request.reviewerId());
        r.setRating(request.rating());
        r.setComment(request.comment());
        PartnerReview saved = reviews.saveAndFlush(r);
        recalculateTrust(p);
        partners.save(p);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> listReviews(Long partnerId) {
        find(partnerId);
        return reviews.findByPartnerIdOrderByCreatedAtDesc(partnerId).stream()
                .map(PartnerMapper::toResponse).toList();
    }

    // ------------------------------------------------------------ Trust

    /** Called by the Offer / Matching / Basket services when something happens to a partner. */
    public TrustResponse recordEvent(Long partnerId, TrustEventType type) {
        Partner p = find(partnerId);
        switch (type) {
            case DONATION_COMPLETED -> p.setCompletedTransactions(p.getCompletedTransactions() + 1);
            case DONATION_CANCELLED -> p.setCancelledTransactions(p.getCancelledTransactions() + 1);
            case REPORT_RECEIVED -> p.setReportsCount(p.getReportsCount() + 1);
        }
        if (p.getStatus() == PartnerStatus.VERIFIED && p.getReportsCount() >= AUTO_SUSPEND_REPORTS) {
            p.setStatus(PartnerStatus.SUSPENDED);
            p.setStatusReason("Automatically suspended: " + p.getReportsCount() + " reports received");
        }
        recalculateTrust(p);
        return toTrust(partners.save(p));
    }

    @Transactional(readOnly = true)
    public TrustResponse trust(Long partnerId) {
        return toTrust(find(partnerId));
    }

    /**
     * Trust score (0-100):
     *   base         : 50 if VERIFIED, else 30
     *   rating part  : average rating / 5 * 30   (15 when there are no reviews yet)
     *   reliability  : completed / (completed + cancelled) * 20   (10 when no history)
     *   penalty      : 5 per report, capped at 30
     */
    void recalculateTrust(Partner p) {
        double base = p.getStatus() == PartnerStatus.VERIFIED ? 50 : 30;
        Double avg = p.getId() == null ? null : reviews.averageRating(p.getId());
        double ratingPart = avg == null ? 15 : avg / 5.0 * 30;
        int total = p.getCompletedTransactions() + p.getCancelledTransactions();
        double reliability = total == 0 ? 10 : (double) p.getCompletedTransactions() / total * 20;
        double penalty = Math.min(p.getReportsCount() * 5, 30);
        int score = (int) Math.round(Math.max(0, Math.min(100, base + ratingPart + reliability - penalty)));
        p.setTrustScore(score);
    }

    private TrustResponse toTrust(Partner p) {
        Double avg = reviews.averageRating(p.getId());
        Double rounded = avg == null ? null : Math.round(avg * 10) / 10.0;
        boolean eligible = p.getStatus() == PartnerStatus.VERIFIED && p.getTrustScore() >= MATCHING_MIN_SCORE;
        return new TrustResponse(p.getId(), p.getStatus(), p.getTrustScore(), PartnerMapper.level(p.getTrustScore()),
                rounded, reviews.countByPartnerId(p.getId()), p.getCompletedTransactions(),
                p.getCancelledTransactions(), p.getReportsCount(), eligible);
    }

    // ------------------------------------------------------------ Stats

    @Transactional(readOnly = true)
    public StatsResponse stats() {
        List<Partner> all = partners.findAll();
        double avg = all.stream().mapToInt(Partner::getTrustScore).average().orElse(0);
        return new StatsResponse(all.size(),
                partners.countByStatus(PartnerStatus.PENDING),
                partners.countByStatus(PartnerStatus.VERIFIED),
                partners.countByStatus(PartnerStatus.REJECTED),
                partners.countByStatus(PartnerStatus.SUSPENDED),
                all.stream().filter(p -> p.getRole() == PartnerRole.DONOR).count(),
                all.stream().filter(p -> p.getRole() == PartnerRole.BENEFICIARY).count(),
                Math.round(avg * 10) / 10.0);
    }

    // ------------------------------------------------------------ Ownership

    public void assignOwner(Long partnerId, String ownerId) {
        find(partnerId).setOwnerId(ownerId);
    }

    @Transactional(readOnly = true)
    public void requireOwnerOrAdmin(Long partnerId, Authentication user) {
        boolean admin = user.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (!admin && !user.getName().equals(find(partnerId).getOwnerId())) {
            throw new AccessDeniedException("You can only manage your own partner");
        }
    }

    private Partner find(Long id) {
        return partners.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Partner " + id + " not found"));
    }
}

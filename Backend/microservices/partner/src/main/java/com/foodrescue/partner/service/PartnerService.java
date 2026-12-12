package com.foodrescue.partner.service;

import com.foodrescue.partner.dto.*;
import com.foodrescue.partner.exception.BadRequestException;
import com.foodrescue.partner.exception.DuplicateResourceException;
import com.foodrescue.partner.exception.ResourceNotFoundException;
import com.foodrescue.partner.model.Partner;
import com.foodrescue.partner.model.PartnerStatus;
import com.foodrescue.partner.model.PartnerType;
import com.foodrescue.partner.repository.PartnerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Transactional
public class PartnerService {

    private static final int MIN_TRUST_TO_OPERATE = 40;

    private final PartnerRepository repository;

    public PartnerService(PartnerRepository repository) {
        this.repository = repository;
    }

    public PartnerResponse create(PartnerRequest request) {
        checkDuplicates(request, null);
        Partner partner = new Partner();
        apply(partner, request);
        return PartnerResponse.from(repository.save(partner));
    }

    @Transactional(readOnly = true)
    public PartnerResponse get(Long id) {
        return PartnerResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public Page<PartnerResponse> search(PartnerType type, PartnerStatus status,
                                        String governorate, String q, Pageable pageable) {
        return repository.search(type, status, blankToNull(governorate), blankToNull(q), pageable)
                .map(PartnerResponse::from);
    }

    public PartnerResponse update(Long id, PartnerRequest request) {
        Partner partner = find(id);
        checkDuplicates(request, id);
        apply(partner, request);
        return PartnerResponse.from(repository.save(partner));
    }

    public PartnerResponse changeStatus(Long id, StatusChangeRequest request) {
        Partner partner = find(id);
        PartnerStatus target = request.status();
        boolean needsReason = target == PartnerStatus.REJECTED || target == PartnerStatus.SUSPENDED;
        if (needsReason && (request.reason() == null || request.reason().isBlank())) {
            throw new BadRequestException("A reason is required when status is " + target);
        }
        partner.setStatus(target);
        partner.setStatusReason(needsReason ? request.reason().trim() : null);
        if (target == PartnerStatus.VERIFIED) {
            partner.setVerifiedAt(LocalDateTime.now());
        }
        return PartnerResponse.from(repository.save(partner));
    }

    public PartnerResponse updateTrustScore(Long id, TrustScoreRequest request) {
        Partner partner = find(id);
        partner.setTrustScore(request.score());
        return PartnerResponse.from(repository.save(partner));
    }

    @Transactional(readOnly = true)
    public EligibilityResponse eligibility(Long id) {
        Partner p = find(id);
        boolean verified = p.getStatus() == PartnerStatus.VERIFIED;
        boolean trusted = p.getTrustScore() >= MIN_TRUST_TO_OPERATE;
        String message = !verified ? "Partner is not verified (status: " + p.getStatus() + ")"
                : !trusted ? "Trust score too low (minimum " + MIN_TRUST_TO_OPERATE + ")"
                : "Partner can publish and claim offers";
        return new EligibilityResponse(p.getId(), verified && trusted, p.getStatus(), p.getTrustScore(), message);
    }

    public void delete(Long id) {
        repository.delete(find(id));
    }

    // ---------- helpers ----------

    private Partner find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found with id " + id));
    }

    private void checkDuplicates(PartnerRequest r, Long selfId) {
        repository.findByEmailIgnoreCase(r.email()).ifPresent(o -> {
            if (!o.getId().equals(selfId))
                throw new DuplicateResourceException("Email already registered: " + r.email());
        });
        repository.findByRegistrationNumber(r.registrationNumber()).ifPresent(o -> {
            if (!o.getId().equals(selfId))
                throw new DuplicateResourceException("Registration number already registered: " + r.registrationNumber());
        });
    }

    private void apply(Partner p, PartnerRequest r) {
        p.setName(r.name().trim());
        p.setType(r.type());
        p.setEmail(r.email().trim().toLowerCase());
        p.setPhone(r.phone());
        p.setAddress(r.address().trim());
        p.setGovernorate(r.governorate().trim());
        p.setRegistrationNumber(r.registrationNumber().trim());
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}

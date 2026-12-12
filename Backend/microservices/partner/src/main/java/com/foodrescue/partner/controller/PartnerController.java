package com.foodrescue.partner.controller;

import com.foodrescue.partner.dto.*;
import com.foodrescue.partner.model.PartnerStatus;
import com.foodrescue.partner.model.PartnerType;
import com.foodrescue.partner.service.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/partners")
@Tag(name = "Partners", description = "Partner registry and trust management")
public class PartnerController {

    private final PartnerService service;

    public PartnerController(PartnerService service) {
        this.service = service;
    }

    @Operation(summary = "Register a new partner (starts as PENDING, trust score 50)")
    @PostMapping
    public ResponseEntity<PartnerResponse> create(@Valid @RequestBody PartnerRequest request) {
        PartnerResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "List / search partners with filters and pagination")
    @GetMapping
    public Page<PartnerResponse> search(
            @RequestParam(required = false) PartnerType type,
            @RequestParam(required = false) PartnerStatus status,
            @RequestParam(required = false) String governorate,
            @RequestParam(required = false) String q,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.search(type, status, governorate, q, pageable);
    }

    @GetMapping("/{id}")
    public PartnerResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public PartnerResponse update(@PathVariable Long id, @Valid @RequestBody PartnerRequest request) {
        return service.update(id, request);
    }

    @Operation(summary = "Verify, reject or suspend a partner (reason required for REJECTED / SUSPENDED)")
    @PatchMapping("/{id}/status")
    public PartnerResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest request) {
        return service.changeStatus(id, request);
    }

    @Operation(summary = "Set the trust score (0-100)")
    @PatchMapping("/{id}/trust-score")
    public PartnerResponse updateTrustScore(@PathVariable Long id, @Valid @RequestBody TrustScoreRequest request) {
        return service.updateTrustScore(id, request);
    }

    @Operation(summary = "Eligibility check for other microservices (verified and trust score >= 40)")
    @GetMapping("/{id}/eligibility")
    public EligibilityResponse eligibility(@PathVariable Long id) {
        return service.eligibility(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}

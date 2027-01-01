package tn.esprit.foodrescue.partner.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tn.esprit.foodrescue.partner.dto.*;
import tn.esprit.foodrescue.partner.model.PartnerCategory;
import tn.esprit.foodrescue.partner.model.PartnerRole;
import tn.esprit.foodrescue.partner.model.PartnerStatus;
import tn.esprit.foodrescue.partner.service.PartnerService;

import java.util.List;

@RestController
@RequestMapping("/api/partners")
@Tag(name = "Partner Registry & Trust")
public class PartnerController {

    private final PartnerService service;

    public PartnerController(PartnerService service) {
        this.service = service;
    }

    // ---------- registry ----------
    @PostMapping
    @Operation(summary = "Register a new partner (status PENDING)")
    public ResponseEntity<PartnerResponse> register(@Valid @RequestBody PartnerRequest request,
                                                    Authentication user) {
        PartnerResponse created = service.register(request);
        service.assignOwner(created.id(), user.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @Operation(summary = "Search partners with filters and pagination")
    public Page<PartnerResponse> search(@RequestParam(required = false) PartnerStatus status,
                                        @RequestParam(required = false) PartnerRole role,
                                        @RequestParam(required = false) PartnerCategory category,
                                        @RequestParam(required = false) String city,
                                        @RequestParam(required = false) String q,
                                        @PageableDefault(size = 10, sort = "trustScore", direction = Sort.Direction.DESC)
                                        Pageable pageable) {
        return service.search(status, role, category, city, q, pageable);
    }

    @GetMapping("/{id}")
    public PartnerResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public PartnerResponse update(@PathVariable Long id, @Valid @RequestBody PartnerRequest request,
                                  Authentication user) {
        service.requireOwnerOrAdmin(id, user);
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/stats")
    @Operation(summary = "Dashboard statistics")
    public StatsResponse stats() {
        return service.stats();
    }

    // ---------- verification workflow (admin) ----------
    @PatchMapping("/{id}/verify")
    @Operation(summary = "Verify a PENDING partner (needs at least one document)")
    public PartnerResponse verify(@PathVariable Long id) {
        return service.verify(id);
    }

    @PatchMapping("/{id}/reject")
    public PartnerResponse reject(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest body) {
        return service.reject(id, body.reason());
    }

    @PatchMapping("/{id}/suspend")
    public PartnerResponse suspend(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest body) {
        return service.suspend(id, body.reason());
    }

    @PatchMapping("/{id}/reactivate")
    public PartnerResponse reactivate(@PathVariable Long id) {
        return service.reactivate(id);
    }

    // ---------- documents ----------
    @PostMapping("/{id}/documents")
    public ResponseEntity<DocumentResponse> addDocument(@PathVariable Long id, @Valid @RequestBody DocumentRequest request,
                                                        Authentication user) {
        service.requireOwnerOrAdmin(id, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addDocument(id, request));
    }

    @GetMapping("/{id}/documents")
    public List<DocumentResponse> documents(@PathVariable Long id, Authentication user) {
        service.requireOwnerOrAdmin(id, user);
        return service.listDocuments(id);
    }

    @DeleteMapping("/{id}/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@PathVariable Long id, @PathVariable Long documentId, Authentication user) {
        service.requireOwnerOrAdmin(id, user);
        service.deleteDocument(id, documentId);
    }

    // ---------- reviews ----------
    @PostMapping("/{id}/reviews")
    public ResponseEntity<ReviewResponse> addReview(@PathVariable Long id, @Valid @RequestBody ReviewRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addReview(id, request));
    }

    @GetMapping("/{id}/reviews")
    public List<ReviewResponse> reviews(@PathVariable Long id) {
        return service.listReviews(id);
    }

    // ---------- trust ----------
    @GetMapping("/{id}/trust")
    @Operation(summary = "Trust details; eligibleForMatching is used by the Matching service")
    public TrustResponse trust(@PathVariable Long id) {
        return service.trust(id);
    }

    @PostMapping("/{id}/events")
    @Operation(summary = "Record a trust event sent by other services (completed, cancelled, report)")
    public TrustResponse event(@PathVariable Long id, @Valid @RequestBody TrustEventRequest request) {
        return service.recordEvent(id, request.type());
    }
}

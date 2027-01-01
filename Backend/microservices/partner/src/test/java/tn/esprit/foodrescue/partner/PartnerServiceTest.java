package tn.esprit.foodrescue.partner;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.foodrescue.partner.dto.*;
import tn.esprit.foodrescue.partner.exception.BusinessException;
import tn.esprit.foodrescue.partner.model.*;
import tn.esprit.foodrescue.partner.service.PartnerService;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class PartnerServiceTest {

    @Autowired
    PartnerService service;

    private PartnerResponse newPartner() {
        String u = UUID.randomUUID().toString().substring(0, 8);
        return service.register(new PartnerRequest(null, "Test " + u, PartnerRole.DONOR, PartnerCategory.RESTAURANT,
                u + "@test.tn", "+21620000000", "Rue 1", "Tunis", "Tunis", "RC-" + u, "Contact", "desc"));
    }

    @Test
    void newPartnerIsPending() {
        assertEquals(PartnerStatus.PENDING, newPartner().status());
    }

    @Test
    void verifyNeedsDocument() {
        PartnerResponse p = newPartner();
        assertThrows(BusinessException.class, () -> service.verify(p.id()));
        service.addDocument(p.id(), new DocumentRequest(DocumentType.TAX_ID, "tax.pdf", null));
        assertEquals(PartnerStatus.VERIFIED, service.verify(p.id()).status());
    }

    @Test
    void reportsAutoSuspendAndLowerScore() {
        PartnerResponse p = newPartner();
        service.addDocument(p.id(), new DocumentRequest(DocumentType.TAX_ID, "tax.pdf", null));
        service.verify(p.id());
        int before = service.trust(p.id()).trustScore();
        for (int i = 0; i < 5; i++) service.recordEvent(p.id(), TrustEventType.REPORT_RECEIVED);
        TrustResponse after = service.trust(p.id());
        assertTrue(after.trustScore() < before);
        assertEquals(PartnerStatus.SUSPENDED, after.status());
        assertFalse(after.eligibleForMatching());
    }

    @Test
    void reviewsOnlyForVerifiedAndOncePerUser() {
        PartnerResponse p = newPartner();
        assertThrows(BusinessException.class, () -> service.addReview(p.id(), new ReviewRequest(1L, 5, "great")));
        service.addDocument(p.id(), new DocumentRequest(DocumentType.TAX_ID, "tax.pdf", null));
        service.verify(p.id());
        service.addReview(p.id(), new ReviewRequest(1L, 5, "great"));
        assertThrows(BusinessException.class, () -> service.addReview(p.id(), new ReviewRequest(1L, 4, "again")));
        assertEquals(5.0, service.trust(p.id()).averageRating());
    }
}

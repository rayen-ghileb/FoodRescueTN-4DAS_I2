package esprit.tn.donationofferservice.service;

import esprit.tn.donationofferservice.client.PartnerClient;
import esprit.tn.donationofferservice.client.PartnerClient.Eligibility;
import esprit.tn.donationofferservice.exception.ConflictException;
import esprit.tn.donationofferservice.exception.ServiceUnavailableException;
import feign.FeignException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DonorVerifierTests {

    private final PartnerClient partners = mock(PartnerClient.class);
    private final DonorVerifier verifier = new DonorVerifier(partners);

    @Test
    void acceptsAVerifiedPartner() {
        when(partners.checkEligibility("1")).thenReturn(new Eligibility(true, "ok"));
        assertDoesNotThrow(() -> verifier.check("1"));
    }

    @Test
    void refusesAPartnerThatIsNotVerified() {
        when(partners.checkEligibility("3")).thenReturn(new Eligibility(false, "Partner is not verified"));
        assertEquals("Partner is not verified",
                assertThrows(ConflictException.class, () -> verifier.check("3")).getMessage());
    }

    @Test
    void refusesAnUnknownPartner() {
        when(partners.checkEligibility("99")).thenThrow(mock(FeignException.NotFound.class));
        assertThrows(ConflictException.class, () -> verifier.check("99"));
    }

    @Test
    void reportsThatPartnerRegistryIsDown() {
        when(partners.checkEligibility("1")).thenThrow(mock(FeignException.ServiceUnavailable.class));
        assertThrows(ServiceUnavailableException.class, () -> verifier.check("1"));
    }
}

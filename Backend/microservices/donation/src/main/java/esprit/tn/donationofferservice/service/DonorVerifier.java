package esprit.tn.donationofferservice.service;

import esprit.tn.donationofferservice.client.PartnerClient;
import esprit.tn.donationofferservice.client.PartnerClient.Eligibility;
import esprit.tn.donationofferservice.exception.ConflictException;
import esprit.tn.donationofferservice.exception.ServiceUnavailableException;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Service;

/** Only a partner verified by Partner Registry can publish an offer. */
@Service
@RequiredArgsConstructor
@Slf4j
public class DonorVerifier {

    private final PartnerClient partnerClient;

    public void check(String donorPartnerId) {
        Eligibility eligibility;
        try {
            eligibility = partnerClient.checkEligibility(donorPartnerId);
        } catch (FeignException.NotFound | FeignException.BadRequest e) {
            throw new ConflictException("Partner " + donorPartnerId + " is not registered");
        } catch (FeignException | OAuth2AuthorizationException e) {
            log.warn("Partner Registry call failed: {}", e.getMessage());
            throw new ServiceUnavailableException("Partner Registry is not available, try again later", e);
        }
        if (!eligibility.eligible()) {
            throw new ConflictException(eligibility.message());
        }
    }
}

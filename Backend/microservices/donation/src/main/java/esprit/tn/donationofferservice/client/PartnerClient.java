package esprit.tn.donationofferservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Partner Registry, found by its Eureka name. */
@FeignClient(name = "partner-service")
public interface PartnerClient {

    @GetMapping("/api/partners/{id}/eligibility")
    Eligibility checkEligibility(@PathVariable("id") String partnerId);

    record Eligibility(boolean eligible, String message) {}
}

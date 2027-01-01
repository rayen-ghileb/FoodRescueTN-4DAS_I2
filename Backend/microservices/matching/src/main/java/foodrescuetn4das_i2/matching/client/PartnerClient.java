package foodrescuetn4das_i2.matching.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;

/** Partner Registry & Trust, found by its Eureka name. */
@FeignClient(name = "partner-service")
public interface PartnerClient {
    @GetMapping("/api/partners/{id}")
    Partner getPartner(@PathVariable("id") String id);

    @GetMapping("/api/partners/{id}/eligibility")
    Eligibility checkEligibility(@PathVariable("id") String id);

    @GetMapping("/api/partners?type=ASSOCIATION&status=VERIFIED&size=50")
    PartnerPage findVerifiedAssociations(@RequestParam("governorate") String governorate);

    record Partner(String id, String name, String type, String governorate, int trustScore) {}
    record Eligibility(boolean eligible, String message) {}
    record PartnerPage(List<Partner> content) {}
}

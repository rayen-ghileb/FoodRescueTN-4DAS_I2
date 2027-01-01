package foodrescuetn4das_i2.surprise.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;
import java.util.List;

/** The name is the one registered in Eureka: no address, and load balancing between instances. */
@FeignClient(name = "donation-offer-service")
public interface DonationClient {

    @GetMapping("/api/offers/{id}")
    Offer getOffer(@PathVariable("id") String id);

    @PostMapping("/api/offers/{id}/reservations")
    Reservation reserve(@PathVariable("id") String offerId, @RequestBody ReservationRequest request);

    @PostMapping("/api/reservations/{id}/release")
    Reservation release(@PathVariable("id") String reservationId);

    record Offer(String id, String donorPartnerId, String status, List<FoodItem> items) {
    }

    record FoodItem(String id, String name, String category, BigDecimal quantityAvailable, String unit) {
    }

    record ReservationRequest(String foodItemId, BigDecimal quantity, String sourceType, String sourceId) {
    }

    record Reservation(String id, String status) {
    }
}

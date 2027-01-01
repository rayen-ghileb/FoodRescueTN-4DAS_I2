package foodrescuetn4das_i2.matching.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.List;

/** Donation Offer, found by its Eureka name. It is the only owner of the stock. */
@FeignClient(name = "donation-offer-service")
public interface DonationClient {
    @GetMapping("/api/offers/{id}")
    Offer getOffer(@PathVariable("id") String id);

    @PostMapping("/api/offers/{id}/reservations")
    Reservation reserve(@PathVariable("id") String offerId, @RequestBody ReservationRequest request);

    @PostMapping("/api/reservations/{id}/release")
    Reservation release(@PathVariable("id") String reservationId);

    record Offer(String id, String donorPartnerId, String status, Location pickupLocation, List<Item> items) {}
    record Location(String address, Double latitude, Double longitude) {}
    record Item(String id, String name, String category, BigDecimal quantityAvailable, String unit) {}
    record ReservationRequest(String foodItemId, BigDecimal quantity, String sourceType, String sourceId) {}
    record Reservation(String id, String status) {}
}

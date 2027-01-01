package foodrescuetn4das_i2.matching.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Volunteer Driver, found by its Eureka name. */
@FeignClient(name = "volunteer")
public interface VolunteerClient {
    @GetMapping("/api/drivers/available")
    List<Candidate> findAvailable(@RequestParam("lat") double latitude, @RequestParam("lng") double longitude);

    @GetMapping("/api/drivers/{id}")
    Driver getDriver(@PathVariable("id") UUID id);

    @PostMapping("/api/drivers/availability/{slotId}/book")
    Slot bookSlot(@PathVariable("slotId") UUID slotId);

    @PostMapping("/api/drivers/availability/{slotId}/release")
    Slot releaseSlot(@PathVariable("slotId") UUID slotId);

    record Candidate(UUID driverId, double distanceKm, Location latestLocation, List<Slot> availableSlots) {}
    record Location(double latitude, double longitude) {}
    record Slot(UUID id, OffsetDateTime startsAt, OffsetDateTime endsAt, String status) {}
    record Driver(UUID id, UUID userId) {}
}

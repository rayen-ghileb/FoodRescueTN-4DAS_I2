package esprit.tn.donationofferservice.controller;

import esprit.tn.donationofferservice.dto.ReservationRequest;
import esprit.tn.donationofferservice.model.StockReservation;
import esprit.tn.donationofferservice.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService service;

    @PostMapping("/offers/{offerId}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public StockReservation reserve(@PathVariable String offerId,
                                    @Valid @RequestBody ReservationRequest request) {
        return service.reserve(offerId, request);
    }

    @GetMapping("/reservations/{id}")
    public StockReservation getById(@PathVariable String id) {
        return service.getById(id);
    }

    @PostMapping("/reservations/{id}/release")
    public StockReservation release(@PathVariable String id) {
        return service.release(id);
    }
}
package esprit.tn.donationofferservice.controller;

import esprit.tn.donationofferservice.dto.OfferRequest;
import esprit.tn.donationofferservice.dto.PhotoRequest;
import esprit.tn.donationofferservice.model.DonationOffer;
import esprit.tn.donationofferservice.model.OfferStatus;
import esprit.tn.donationofferservice.service.DonationOfferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/offers")
@RequiredArgsConstructor
public class DonationOfferController {

    private final DonationOfferService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DonationOffer create(@Valid @RequestBody OfferRequest request) {
        return service.create(request);
    }

    @GetMapping("/{id}")
    public DonationOffer getById(@PathVariable String id) {
        return service.getById(id);
    }

    @GetMapping
    public List<DonationOffer> list(@RequestParam(required = false) String donorPartnerId,
                                    @RequestParam(required = false) OfferStatus status) {
        return service.list(donorPartnerId, status);
    }

    @PutMapping("/{id}")
    public DonationOffer update(@PathVariable String id, @Valid @RequestBody OfferRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/cancel")
    public DonationOffer cancel(@PathVariable String id) {
        return service.cancel(id);
    }

    @PostMapping("/{id}/photos")
    @ResponseStatus(HttpStatus.CREATED)
    public DonationOffer addPhoto(@PathVariable String id, @Valid @RequestBody PhotoRequest request) {
        return service.addPhoto(id, request);
    }
}
package esprit.tn.donationofferservice.service;

import esprit.tn.donationofferservice.dto.ReservationRequest;
import esprit.tn.donationofferservice.exception.ConflictException;
import esprit.tn.donationofferservice.exception.ResourceNotFoundException;
import esprit.tn.donationofferservice.model.*;
import esprit.tn.donationofferservice.repository.DonationOfferRepository;
import esprit.tn.donationofferservice.repository.StockReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final DonationOfferService offerService;
    private final DonationOfferRepository offerRepository;
    private final StockReservationRepository reservationRepository;

    public StockReservation reserve(String offerId, ReservationRequest request) {
        DonationOffer offer = offerService.getById(offerId);

        if (offer.getStatus() != OfferStatus.AVAILABLE) {
            throw new ConflictException("Offer is not available (status: " + offer.getStatus() + ")");
        }
        if (Instant.now().isAfter(offer.getPickupWindowEnd())) {
            throw new ConflictException("The pickup window for this offer has ended");
        }

        FoodItem item = findItem(offer, request.foodItemId());
        if (item.getQuantityAvailable().compareTo(request.quantity()) < 0) {
            throw new ConflictException("Not enough stock: only "
                    + item.getQuantityAvailable() + " " + item.getUnit() + " available");
        }

        item.setQuantityAvailable(item.getQuantityAvailable().subtract(request.quantity()));
        boolean nothingLeft = offer.getItems().stream()
                .allMatch(i -> i.getQuantityAvailable().signum() == 0);
        if (nothingLeft) {
            offer.setStatus(OfferStatus.RESERVED);
        }
        offerRepository.save(offer);

        StockReservation reservation = new StockReservation();
        reservation.setId(UUID.randomUUID().toString());
        reservation.setOfferId(offerId);
        reservation.setFoodItemId(item.getId());
        reservation.setSourceType(request.sourceType());
        reservation.setSourceId(request.sourceId());
        reservation.setQuantity(request.quantity());
        reservation.setExpiresAt(offer.getPickupWindowEnd());
        reservation.setStatus(ReservationStatus.ACTIVE);
        return reservationRepository.save(reservation);
    }

    public StockReservation getById(String id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found: " + id));
    }

    public StockReservation release(String id) {
        StockReservation reservation = getById(id);
        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new ConflictException("Reservation is already " + reservation.getStatus());
        }

        DonationOffer offer = offerService.getById(reservation.getOfferId());
        FoodItem item = findItem(offer, reservation.getFoodItemId());
        item.setQuantityAvailable(item.getQuantityAvailable().add(reservation.getQuantity()));
        if (offer.getStatus() == OfferStatus.RESERVED) {
            offer.setStatus(OfferStatus.AVAILABLE);
        }
        offerRepository.save(offer);

        reservation.setStatus(ReservationStatus.RELEASED);
        return reservationRepository.save(reservation);
    }

    private FoodItem findItem(DonationOffer offer, String foodItemId) {
        return offer.getItems().stream()
                .filter(i -> i.getId().equals(foodItemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found: " + foodItemId));
    }
}
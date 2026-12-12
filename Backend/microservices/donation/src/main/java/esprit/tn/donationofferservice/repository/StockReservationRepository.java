package esprit.tn.donationofferservice.repository;

import esprit.tn.donationofferservice.model.ReservationStatus;
import esprit.tn.donationofferservice.model.StockReservation;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface StockReservationRepository extends MongoRepository<StockReservation, String> {
    List<StockReservation> findByOfferIdAndStatus(String offerId, ReservationStatus status);
    boolean existsByOfferIdAndStatus(String offerId, ReservationStatus status);
}
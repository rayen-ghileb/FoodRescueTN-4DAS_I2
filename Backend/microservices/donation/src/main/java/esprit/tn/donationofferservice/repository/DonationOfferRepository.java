package esprit.tn.donationofferservice.repository;

import esprit.tn.donationofferservice.model.DonationOffer;
import esprit.tn.donationofferservice.model.OfferStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface DonationOfferRepository extends MongoRepository<DonationOffer, String> {
    List<DonationOffer> findByDonorPartnerId(String donorPartnerId);
    List<DonationOffer> findByStatus(OfferStatus status);
}
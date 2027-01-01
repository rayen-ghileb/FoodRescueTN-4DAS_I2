package foodrescuetn4das_i2.surprise.service;

import feign.FeignException;
import foodrescuetn4das_i2.surprise.client.DonationClient;
import foodrescuetn4das_i2.surprise.client.DonationClient.FoodItem;
import foodrescuetn4das_i2.surprise.client.DonationClient.Offer;
import foodrescuetn4das_i2.surprise.client.DonationClient.ReservationRequest;
import foodrescuetn4das_i2.surprise.exception.BusinessRuleException;
import foodrescuetn4das_i2.surprise.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Supplier;

/** Calls to the Donation Offer service, with its errors translated into ours. */
@Service
public class DonationStockService {

    private static final Logger log = LoggerFactory.getLogger(DonationStockService.class);

    private final DonationClient donationClient;

    public DonationStockService(DonationClient donationClient) {
        this.donationClient = donationClient;
    }

    /** Checks that the offer can provide this many kg of the item. */
    public BasketSource findSource(UUID offerId, String foodItemId, BigDecimal kilograms) {
        Offer offer = call(() -> donationClient.getOffer(offerId.toString()));
        if (!"AVAILABLE".equals(offer.status())) {
            throw new BusinessRuleException("The offer is not available (status " + offer.status() + ")");
        }
        FoodItem item = offer.items().stream()
                .filter(candidate -> candidate.id().equals(foodItemId))
                .findFirst()
                .orElseThrow(() -> new BusinessRuleException("The offer has no food item " + foodItemId));
        if (!"kg".equalsIgnoreCase(item.unit())) {
            throw new BusinessRuleException("Baskets can only be made from items measured in kg");
        }
        if (item.quantityAvailable().compareTo(kilograms) < 0) {
            throw new BusinessRuleException("The offer only has " + item.quantityAvailable().toPlainString()
                    + " kg left, " + kilograms.toPlainString() + " kg needed");
        }
        return new BasketSource(offer.donorPartnerId(), item.category());
    }

    /** Returns the reservation id. */
    public String reserve(UUID offerId, String foodItemId, BigDecimal kilograms, UUID orderId) {
        return call(() -> donationClient.reserve(offerId.toString(),
                new ReservationRequest(foodItemId, kilograms, "BASKET_ORDER", orderId.toString()))).id();
    }

    public void release(String reservationId) {
        try {
            call(() -> donationClient.release(reservationId));
        } catch (BusinessRuleException alreadyReleased) {
            // The donor cancelled the offer, which releases its reservations.
            log.info("Reservation {} was already closed", reservationId);
        }
    }

    private <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (FeignException.NotFound exception) {
            throw new BusinessRuleException("The donation offer or its reservation no longer exists");
        } catch (FeignException.Conflict exception) {
            throw new BusinessRuleException("The donation offer no longer has enough stock or is closed");
        } catch (FeignException | OAuth2AuthorizationException exception) {
            log.warn("Donation Offer service call failed: {}", exception.getMessage());
            throw new ServiceUnavailableException("The Donation Offer service is not available, try again later",
                    exception);
        }
    }

    public record BasketSource(String donorPartnerId, String foodCategory) {
    }
}

package foodrescuetn4das_i2.surprise.service;

import foodrescuetn4das_i2.surprise.dto.BasketRequest;
import foodrescuetn4das_i2.surprise.dto.BasketResponse;
import foodrescuetn4das_i2.surprise.dto.DescriptionRequest;
import foodrescuetn4das_i2.surprise.dto.DescriptionResponse;
import foodrescuetn4das_i2.surprise.entity.BasketDescription;
import foodrescuetn4das_i2.surprise.entity.BasketStatus;
import foodrescuetn4das_i2.surprise.entity.OrderStatus;
import foodrescuetn4das_i2.surprise.entity.SurpriseBasket;
import foodrescuetn4das_i2.surprise.exception.BusinessRuleException;
import foodrescuetn4das_i2.surprise.exception.ResourceNotFoundException;
import foodrescuetn4das_i2.surprise.repository.BasketDescriptionRepository;
import foodrescuetn4das_i2.surprise.repository.BasketOrderRepository;
import foodrescuetn4das_i2.surprise.repository.SurpriseBasketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class SurpriseBasketService {

    private static final List<OrderStatus> ACTIVE_ORDER_STATUSES = List.of(OrderStatus.RESERVED, OrderStatus.PAID);

    private final SurpriseBasketRepository basketRepository;
    private final BasketDescriptionRepository descriptionRepository;
    private final BasketOrderRepository orderRepository;
    private final DonationStockService donationStock;

    public SurpriseBasketService(SurpriseBasketRepository basketRepository,
                                 BasketDescriptionRepository descriptionRepository,
                                 BasketOrderRepository orderRepository,
                                 DonationStockService donationStock) {
        this.basketRepository = basketRepository;
        this.descriptionRepository = descriptionRepository;
        this.orderRepository = orderRepository;
        this.donationStock = donationStock;
    }

    public BasketResponse create(BasketRequest request) {
        SurpriseBasket basket = new SurpriseBasket();
        linkToStock(basket, request);
        applyRequest(basket, request);
        basket.setStatus(request.quantityAvailable() > 0 ? BasketStatus.AVAILABLE : BasketStatus.SOLD_OUT);
        return BasketResponse.from(basketRepository.save(basket));
    }

    @Transactional(readOnly = true)
    public List<BasketResponse> findAll(String governorate, BasketStatus status) {
        boolean hasGovernorate = governorate != null && !governorate.isBlank();
        List<SurpriseBasket> baskets;
        if (hasGovernorate && status != null) {
            baskets = basketRepository.findByGovernorateIgnoreCaseAndStatus(governorate.trim(), status);
        } else if (hasGovernorate) {
            baskets = basketRepository.findByGovernorateIgnoreCase(governorate.trim());
        } else if (status != null) {
            baskets = basketRepository.findByStatus(status);
        } else {
            baskets = basketRepository.findAll();
        }
        return baskets.stream().map(BasketResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BasketResponse findById(UUID id) {
        return BasketResponse.from(getBasket(id));
    }

    public BasketResponse update(UUID id, BasketRequest request) {
        SurpriseBasket basket = getBasket(id);
        if (basket.getStatus() == BasketStatus.CANCELLED) {
            throw new BusinessRuleException("A cancelled basket cannot be modified");
        }
        if (needsStockCheck(basket, request)) {
            linkToStock(basket, request);
        }
        applyRequest(basket, request);
        basket.setStatus(request.quantityAvailable() > 0 ? BasketStatus.AVAILABLE : BasketStatus.SOLD_OUT);
        return BasketResponse.from(basket);
    }

    public BasketResponse cancel(UUID id) {
        SurpriseBasket basket = getBasket(id);
        if (orderRepository.existsBySurpriseBasketIdAndStatusIn(id, ACTIVE_ORDER_STATUSES)) {
            throw new BusinessRuleException("The basket still has reserved or paid orders");
        }
        basket.setStatus(BasketStatus.CANCELLED);
        return BasketResponse.from(basket);
    }

    public void delete(UUID id) {
        SurpriseBasket basket = getBasket(id);
        // Orders are kept for history and impact statistics, so a basket that was ordered is cancelled, not deleted.
        if (orderRepository.existsBySurpriseBasketId(id)) {
            throw new BusinessRuleException("A basket that already has orders cannot be deleted; cancel it instead");
        }
        descriptionRepository.deleteBySurpriseBasketId(id);
        basketRepository.delete(basket);
    }

    public DescriptionResponse addDescription(UUID basketId, DescriptionRequest request) {
        SurpriseBasket basket = getBasket(basketId);
        BasketDescription description = new BasketDescription();
        description.setSurpriseBasket(basket);
        description.setCategory(request.category().trim());
        description.setDescription(request.description().trim());
        description.setAllergenInfo(request.allergenInfo());
        return DescriptionResponse.from(descriptionRepository.save(description));
    }

    @Transactional(readOnly = true)
    public List<DescriptionResponse> findDescriptions(UUID basketId) {
        getBasket(basketId);
        return descriptionRepository.findBySurpriseBasketId(basketId).stream()
                .map(DescriptionResponse::from)
                .toList();
    }

    public void deleteDescription(UUID basketId, UUID descriptionId) {
        BasketDescription description = descriptionRepository.findByIdAndSurpriseBasketId(descriptionId, basketId)
                .orElseThrow(() -> new ResourceNotFoundException("Description", descriptionId));
        descriptionRepository.delete(description);
    }

    private SurpriseBasket getBasket(UUID id) {
        return basketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Basket", id));
    }

    /** A new price or name does not concern the Donation service. */
    private boolean needsStockCheck(SurpriseBasket basket, BasketRequest request) {
        boolean sameContent = request.offerId().equals(basket.getOfferId())
                && request.foodItemId().equals(basket.getFoodItemId())
                && basket.getWeightKg() != null && request.weightKg().compareTo(basket.getWeightKg()) == 0;
        if (!sameContent && orderRepository.existsBySurpriseBasketIdAndStatusIn(basket.getId(), ACTIVE_ORDER_STATUSES)) {
            throw new BusinessRuleException("The content of a basket cannot change while it has active orders");
        }
        return !sameContent || request.quantityAvailable() > basket.getQuantityAvailable();
    }

    private void linkToStock(SurpriseBasket basket, BasketRequest request) {
        BigDecimal kilograms = request.weightKg().multiply(BigDecimal.valueOf(request.quantityAvailable()));
        DonationStockService.BasketSource source =
                donationStock.findSource(request.offerId(), request.foodItemId(), kilograms);
        basket.setFoodItemId(request.foodItemId());
        basket.setWeightKg(request.weightKg());
        basket.setDonorPartnerId(source.donorPartnerId());
        basket.setFoodCategory(source.foodCategory());
    }

    private void applyRequest(SurpriseBasket basket, BasketRequest request) {
        basket.setOfferId(request.offerId());
        basket.setName(request.name().trim());
        basket.setPrice(request.price());
        basket.setQuantityAvailable(request.quantityAvailable());
        basket.setGovernorate(request.governorate() == null ? null : request.governorate().trim());
    }
}

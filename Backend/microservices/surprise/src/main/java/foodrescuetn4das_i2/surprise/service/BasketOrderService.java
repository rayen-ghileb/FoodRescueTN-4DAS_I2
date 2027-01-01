package foodrescuetn4das_i2.surprise.service;

import foodrescuetn4das_i2.surprise.dto.CollectRequest;
import foodrescuetn4das_i2.surprise.dto.OrderRequest;
import foodrescuetn4das_i2.surprise.dto.OrderResponse;
import foodrescuetn4das_i2.surprise.entity.BasketOrder;
import foodrescuetn4das_i2.surprise.entity.BasketStatus;
import foodrescuetn4das_i2.surprise.entity.OrderStatus;
import foodrescuetn4das_i2.surprise.entity.PaymentSimulation;
import foodrescuetn4das_i2.surprise.entity.PaymentStatus;
import foodrescuetn4das_i2.surprise.entity.PickupCode;
import foodrescuetn4das_i2.surprise.entity.SurpriseBasket;
import foodrescuetn4das_i2.surprise.exception.BusinessRuleException;
import foodrescuetn4das_i2.surprise.exception.InvalidPickupCodeException;
import foodrescuetn4das_i2.surprise.exception.ResourceNotFoundException;
import foodrescuetn4das_i2.surprise.repository.BasketOrderRepository;
import foodrescuetn4das_i2.surprise.repository.PaymentSimulationRepository;
import foodrescuetn4das_i2.surprise.repository.PickupCodeRepository;
import foodrescuetn4das_i2.surprise.repository.SurpriseBasketRepository;
import foodrescuetn4das_i2.surprise.messaging.BasketCollected;
import foodrescuetn4das_i2.surprise.messaging.EventOutbox;
import foodrescuetn4das_i2.surprise.security.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class BasketOrderService {

    // No 0/O or 1/I so the code is easy to read at the counter.
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;

    private final SurpriseBasketRepository basketRepository;
    private final BasketOrderRepository orderRepository;
    private final PickupCodeRepository pickupCodeRepository;
    private final PaymentSimulationRepository paymentRepository;
    private final DonationStockService donationStock;
    private final EventOutbox eventOutbox;
    private final long pickupCodeValidityHours;
    private final SecureRandom random = new SecureRandom();

    public BasketOrderService(SurpriseBasketRepository basketRepository,
                              BasketOrderRepository orderRepository,
                              PickupCodeRepository pickupCodeRepository,
                              PaymentSimulationRepository paymentRepository,
                              DonationStockService donationStock,
                              EventOutbox eventOutbox,
                              @Value("${surprise.pickup-code.validity-hours:24}") long pickupCodeValidityHours) {
        this.basketRepository = basketRepository;
        this.orderRepository = orderRepository;
        this.pickupCodeRepository = pickupCodeRepository;
        this.paymentRepository = paymentRepository;
        this.donationStock = donationStock;
        this.eventOutbox = eventOutbox;
        this.pickupCodeValidityHours = pickupCodeValidityHours;
    }

    public OrderResponse create(OrderRequest request, CurrentUser buyer) {
        SurpriseBasket basket = basketRepository.findByIdForUpdate(request.basketId())
                .orElseThrow(() -> new ResourceNotFoundException("Basket", request.basketId()));

        if (basket.getStatus() != BasketStatus.AVAILABLE) {
            throw new BusinessRuleException("Basket is not available (status " + basket.getStatus() + ")");
        }
        if (request.quantity() > basket.getQuantityAvailable()) {
            throw new BusinessRuleException("Only " + basket.getQuantityAvailable() + " basket(s) left");
        }

        basket.setQuantityAvailable(basket.getQuantityAvailable() - request.quantity());
        if (basket.getQuantityAvailable() == 0) {
            basket.setStatus(BasketStatus.SOLD_OUT);
        }

        BasketOrder order = new BasketOrder();
        order.setSurpriseBasket(basket);
        order.setBuyerUserId(buyer.id());
        order.setQuantity(request.quantity());
        order.setTotalPrice(basket.getPrice()
                .multiply(BigDecimal.valueOf(request.quantity()))
                .setScale(2, RoundingMode.HALF_UP));
        order.setStatus(OrderStatus.RESERVED);
        order = orderRepository.save(order);

        PickupCode code = new PickupCode();
        code.setBasketOrder(order);
        code.setCode(generateUniqueCode());
        code.setExpiresAt(LocalDateTime.now().plusHours(pickupCodeValidityHours));
        order.setPickupCode(pickupCodeRepository.save(code));

        PaymentSimulation payment = new PaymentSimulation();
        payment.setBasketOrder(order);
        payment.setAmountTND(order.getTotalPrice());
        payment.setStatus(PaymentStatus.PENDING);
        order.setPaymentSimulation(paymentRepository.save(payment));

        // Last step: if the Donation service refuses or is down, everything above is rolled back.
        if (basket.isLinkedToStock()) {
            orderRepository.flush();
            order.setReservationId(donationStock.reserve(
                    basket.getOfferId(), basket.getFoodItemId(), kilograms(order), order.getId()));
        }
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(UUID id, CurrentUser user) {
        return visibleTo(user, getOrder(id));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findAll(UUID buyerUserId, UUID basketId, CurrentUser user) {
        if (!user.admin() && !user.donor()) {
            buyerUserId = user.id();
        }
        List<BasketOrder> orders;
        if (buyerUserId != null && basketId != null) {
            orders = orderRepository.findByBuyerUserIdAndSurpriseBasketId(buyerUserId, basketId);
        } else if (buyerUserId != null) {
            orders = orderRepository.findByBuyerUserId(buyerUserId);
        } else if (basketId != null) {
            orders = orderRepository.findBySurpriseBasketId(basketId);
        } else {
            orders = orderRepository.findAll();
        }
        return orders.stream().map(order -> visibleTo(user, order)).toList();
    }

    /** Simulated payment: no real money is moved. */
    public OrderResponse pay(UUID id, CurrentUser user) {
        BasketOrder order = lockOwnOrder(id, user);
        if (order.getStatus() != OrderStatus.RESERVED) {
            throw new BusinessRuleException("Only a RESERVED order can be paid (status " + order.getStatus() + ")");
        }
        PaymentSimulation payment = order.getPaymentSimulation();
        payment.setStatus(PaymentStatus.SIMULATED_SUCCESS);
        payment.setProcessedAt(LocalDateTime.now());
        order.setStatus(OrderStatus.PAID);
        return OrderResponse.from(order);
    }

    public OrderResponse collect(UUID id, CollectRequest request) {
        BasketOrder order = lockOrder(id);
        if (order.getStatus() != OrderStatus.PAID) {
            throw new BusinessRuleException("Only a PAID order can be collected (status " + order.getStatus() + ")");
        }
        PickupCode code = order.getPickupCode();
        if (!code.getCode().equalsIgnoreCase(request.code().trim())) {
            throw new InvalidPickupCodeException();
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(code.getExpiresAt())) {
            throw new BusinessRuleException("The pickup code expired at " + code.getExpiresAt());
        }
        code.setRedeemedAt(now);
        order.setStatus(OrderStatus.COLLECTED);
        if (order.getSurpriseBasket().isLinkedToStock()) {
            eventOutbox.add(BasketCollected.of(order));
        }
        return OrderResponse.from(order).withoutPickupCode();
    }

    public OrderResponse cancel(UUID id, CurrentUser user) {
        BasketOrder order = lockOwnOrder(id, user);
        if (order.getStatus() != OrderStatus.RESERVED && order.getStatus() != OrderStatus.PAID) {
            throw new BusinessRuleException("Only a RESERVED or PAID order can be cancelled (status "
                    + order.getStatus() + ")");
        }
        // Give the stock back to the basket.
        SurpriseBasket basket = basketRepository.findByIdForUpdate(order.getSurpriseBasket().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Basket", order.getSurpriseBasket().getId()));
        basket.setQuantityAvailable(basket.getQuantityAvailable() + order.getQuantity());
        if (basket.getStatus() == BasketStatus.SOLD_OUT) {
            basket.setStatus(BasketStatus.AVAILABLE);
        }
        order.setStatus(OrderStatus.CANCELLED);
        if (order.getReservationId() != null) {
            donationStock.release(order.getReservationId());
        }
        return OrderResponse.from(order);
    }

    private static BigDecimal kilograms(BasketOrder order) {
        return order.getSurpriseBasket().getWeightKg().multiply(BigDecimal.valueOf(order.getQuantity()));
    }

    /** A citizen only sees their own orders; the shop sees them without the pickup code. */
    private static OrderResponse visibleTo(CurrentUser user, BasketOrder order) {
        boolean own = order.getBuyerUserId().equals(user.id());
        if (!own && !user.admin() && !user.donor()) {
            throw new ResourceNotFoundException("Order", order.getId());
        }
        OrderResponse response = OrderResponse.from(order);
        return own || user.admin() ? response : response.withoutPickupCode();
    }

    private BasketOrder lockOwnOrder(UUID id, CurrentUser user) {
        BasketOrder order = lockOrder(id);
        if (!user.admin() && !order.getBuyerUserId().equals(user.id())) {
            throw new ResourceNotFoundException("Order", id);
        }
        return order;
    }

    private BasketOrder lockOrder(UUID id) {
        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order", id));
    }

    private BasketOrder getOrder(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order", id));
    }

    private String generateUniqueCode() {
        String code;
        do {
            StringBuilder builder = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                builder.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            code = builder.toString();
        } while (pickupCodeRepository.existsByCode(code));
        return code;
    }
}

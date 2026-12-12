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
    private final long pickupCodeValidityHours;
    private final SecureRandom random = new SecureRandom();

    public BasketOrderService(SurpriseBasketRepository basketRepository,
                              BasketOrderRepository orderRepository,
                              PickupCodeRepository pickupCodeRepository,
                              PaymentSimulationRepository paymentRepository,
                              @Value("${surprise.pickup-code.validity-hours:24}") long pickupCodeValidityHours) {
        this.basketRepository = basketRepository;
        this.orderRepository = orderRepository;
        this.pickupCodeRepository = pickupCodeRepository;
        this.paymentRepository = paymentRepository;
        this.pickupCodeValidityHours = pickupCodeValidityHours;
    }

    public OrderResponse create(OrderRequest request) {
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
        order.setBuyerUserId(request.buyerUserId());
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

        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(UUID id) {
        return OrderResponse.from(getOrder(id));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findAll(UUID buyerUserId, UUID basketId) {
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
        return orders.stream().map(OrderResponse::from).toList();
    }

    /** Simulated payment: no real money is moved. */
    public OrderResponse pay(UUID id) {
        BasketOrder order = getOrder(id);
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
        BasketOrder order = getOrder(id);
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
        return OrderResponse.from(order);
    }

    public OrderResponse cancel(UUID id) {
        BasketOrder order = getOrder(id);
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
        return OrderResponse.from(order);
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

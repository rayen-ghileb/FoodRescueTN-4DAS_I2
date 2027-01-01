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
import foodrescuetn4das_i2.surprise.exception.ServiceUnavailableException;
import foodrescuetn4das_i2.surprise.messaging.BasketCollected;
import foodrescuetn4das_i2.surprise.messaging.EventOutbox;
import foodrescuetn4das_i2.surprise.security.CurrentUser;
import org.mockito.ArgumentCaptor;
import foodrescuetn4das_i2.surprise.repository.BasketOrderRepository;
import foodrescuetn4das_i2.surprise.repository.PaymentSimulationRepository;
import foodrescuetn4das_i2.surprise.repository.PickupCodeRepository;
import foodrescuetn4das_i2.surprise.repository.SurpriseBasketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BasketOrderServiceTests {

    private final SurpriseBasketRepository basketRepository = mock(SurpriseBasketRepository.class);
    private final BasketOrderRepository orderRepository = mock(BasketOrderRepository.class);
    private final PickupCodeRepository pickupCodeRepository = mock(PickupCodeRepository.class);
    private final PaymentSimulationRepository paymentRepository = mock(PaymentSimulationRepository.class);
    private final DonationStockService donationStock = mock(DonationStockService.class);
    private final EventOutbox eventOutbox = mock(EventOutbox.class);
    private final CurrentUser citizen = new CurrentUser(UUID.randomUUID(), false, false);
    private final CurrentUser shop = new CurrentUser(UUID.randomUUID(), false, true);
    private final BasketOrderService service = new BasketOrderService(
            basketRepository, orderRepository, pickupCodeRepository, paymentRepository,
            donationStock, eventOutbox, 24);

    private final UUID basketId = UUID.randomUUID();
    private SurpriseBasket basket;

    @BeforeEach
    void setUp() {
        basket = new SurpriseBasket() {
            @Override
            public UUID getId() {
                return basketId;
            }
        };
        basket.setName("Bakery basket");
        basket.setPrice(new BigDecimal("7.50"));
        basket.setQuantityAvailable(3);
        basket.setStatus(BasketStatus.AVAILABLE);
        when(basketRepository.findByIdForUpdate(basketId)).thenReturn(Optional.of(basket));
        when(orderRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        when(pickupCodeRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        when(paymentRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        when(pickupCodeRepository.existsByCode(anyString())).thenReturn(false);
    }

    @Test
    void createReservesStockComputesTotalAndGeneratesPickupCode() {
        OrderResponse order = service.create(new OrderRequest(basketId, 2), citizen);

        assertThat(order.status()).isEqualTo(OrderStatus.RESERVED);
        assertThat(order.totalPrice()).isEqualByComparingTo("15.00");
        assertThat(order.pickupCode()).hasSize(8);
        assertThat(order.paymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(basket.getQuantityAvailable()).isEqualTo(1);
        assertThat(basket.getStatus()).isEqualTo(BasketStatus.AVAILABLE);
    }

    @Test
    void lastBasketsMarkTheBasketSoldOut() {
        service.create(new OrderRequest(basketId, 3), citizen);

        assertThat(basket.getQuantityAvailable()).isZero();
        assertThat(basket.getStatus()).isEqualTo(BasketStatus.SOLD_OUT);
    }

    @Test
    void refusesToOversell() {
        assertThatThrownBy(() -> service.create(new OrderRequest(basketId, 4), citizen))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only 3");
        assertThat(basket.getQuantityAvailable()).isEqualTo(3);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void refusesACancelledBasket() {
        basket.setStatus(BasketStatus.CANCELLED);

        assertThatThrownBy(() -> service.create(new OrderRequest(basketId, 1), citizen))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void unknownBasketIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(basketRepository.findByIdForUpdate(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new OrderRequest(unknown, 1), citizen))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void payThenCollectWithTheRightCode() {
        BasketOrder order = existingOrder(OrderStatus.RESERVED, "K7Q2M9XA");

        assertThat(service.pay(order.getId(), citizen).status()).isEqualTo(OrderStatus.PAID);
        OrderResponse collected = service.collect(order.getId(), new CollectRequest("k7q2m9xa"));

        assertThat(collected.status()).isEqualTo(OrderStatus.COLLECTED);
        assertThat(collected.collectedAt()).isNotNull();
        assertThat(collected.paymentStatus()).isEqualTo(PaymentStatus.SIMULATED_SUCCESS);
    }

    @Test
    void collectRefusesAWrongCode() {
        BasketOrder order = existingOrder(OrderStatus.PAID, "K7Q2M9XA");

        assertThatThrownBy(() -> service.collect(order.getId(), new CollectRequest("WRONG123")))
                .isInstanceOf(InvalidPickupCodeException.class);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void collectRefusesAnUnpaidOrder() {
        BasketOrder order = existingOrder(OrderStatus.RESERVED, "K7Q2M9XA");

        assertThatThrownBy(() -> service.collect(order.getId(), new CollectRequest("K7Q2M9XA")))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void cancelGivesTheStockBackAndReopensASoldOutBasket() {
        basket.setQuantityAvailable(0);
        basket.setStatus(BasketStatus.SOLD_OUT);
        BasketOrder order = existingOrder(OrderStatus.PAID, "K7Q2M9XA");

        assertThat(service.cancel(order.getId(), citizen).status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(basket.getQuantityAvailable()).isEqualTo(2);
        assertThat(basket.getStatus()).isEqualTo(BasketStatus.AVAILABLE);
    }

    @Test
    void aCollectedOrderCannotBeCancelled() {
        BasketOrder order = existingOrder(OrderStatus.COLLECTED, "K7Q2M9XA");

        assertThatThrownBy(() -> service.cancel(order.getId(), citizen)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void createReservesTheKilogramsInTheDonationService() {
        linkBasketToStock();
        when(donationStock.reserve(eq(basket.getOfferId()), eq("item-1"), any(), any())).thenReturn("reservation-1");

        service.create(new OrderRequest(basketId, 2), citizen);

        ArgumentCaptor<BigDecimal> kilograms = ArgumentCaptor.forClass(BigDecimal.class);
        verify(donationStock).reserve(any(), any(), kilograms.capture(), any());
        assertThat(kilograms.getValue()).isEqualByComparingTo("3.0");
    }

    @Test
    void noOrderWhenTheDonationServiceIsDown() {
        linkBasketToStock();
        when(donationStock.reserve(any(), any(), any(), any()))
                .thenThrow(new ServiceUnavailableException("down", null));

        assertThatThrownBy(() -> service.create(new OrderRequest(basketId, 1), citizen))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void cancelReleasesTheReservation() {
        BasketOrder order = existingOrder(OrderStatus.PAID, "K7Q2M9XA");
        order.setReservationId("reservation-1");

        service.cancel(order.getId(), citizen);

        verify(donationStock).release("reservation-1");
    }

    @Test
    void collectPublishesTheFoodSaved() {
        linkBasketToStock();
        BasketOrder order = existingOrder(OrderStatus.PAID, "K7Q2M9XA");

        service.collect(order.getId(), new CollectRequest("K7Q2M9XA"));

        ArgumentCaptor<BasketCollected> event = ArgumentCaptor.forClass(BasketCollected.class);
        verify(eventOutbox).add(event.capture());
        assertThat(event.getValue().foodKg()).isEqualByComparingTo("3.0");
        assertThat(event.getValue().orderId()).isEqualTo(order.getId());
        assertThat(event.getValue().donorPartnerId()).isEqualTo("1");
    }

    @Test
    void theShopDoesNotSeeThePickupCodeAndOtherCitizensDoNotSeeTheOrder() {
        BasketOrder order = existingOrder(OrderStatus.PAID, "K7Q2M9XA");

        assertThat(service.findById(order.getId(), citizen).pickupCode()).isEqualTo("K7Q2M9XA");
        assertThat(service.findById(order.getId(), shop).pickupCode()).isNull();
        CurrentUser other = new CurrentUser(UUID.randomUUID(), false, false);
        assertThatThrownBy(() -> service.findById(order.getId(), other)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.pay(order.getId(), other)).isInstanceOf(ResourceNotFoundException.class);
    }

    private void linkBasketToStock() {
        basket.setOfferId(UUID.randomUUID());
        basket.setFoodItemId("item-1");
        basket.setWeightKg(new BigDecimal("1.5"));
        basket.setDonorPartnerId("1");
    }

    private BasketOrder existingOrder(OrderStatus status, String codeValue) {
        BasketOrder order = mockableOrder();
        order.setSurpriseBasket(basket);
        order.setBuyerUserId(citizen.id());
        order.setQuantity(2);
        order.setTotalPrice(new BigDecimal("15.00"));
        order.setStatus(status);

        PickupCode code = new PickupCode();
        code.setCode(codeValue);
        code.setExpiresAt(LocalDateTime.now().plusHours(2));
        order.setPickupCode(code);

        PaymentSimulation payment = new PaymentSimulation();
        payment.setAmountTND(order.getTotalPrice());
        payment.setStatus(status == OrderStatus.RESERVED ? PaymentStatus.PENDING : PaymentStatus.SIMULATED_SUCCESS);
        order.setPaymentSimulation(payment);
        return order;
    }

    private BasketOrder mockableOrder() {
        UUID id = UUID.randomUUID();
        BasketOrder order = new BasketOrder() {
            @Override
            public UUID getId() {
                return id;
            }
        };
        when(orderRepository.findById(id)).thenReturn(Optional.of(order));
        when(orderRepository.findByIdForUpdate(id)).thenReturn(Optional.of(order));
        return order;
    }
}

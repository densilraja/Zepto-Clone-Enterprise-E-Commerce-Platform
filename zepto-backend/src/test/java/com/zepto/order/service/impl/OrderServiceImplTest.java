package com.zepto.order.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.zepto.address.entity.Address;
import com.zepto.address.entity.AddressType;
import com.zepto.address.service.AddressService;
import com.zepto.cart.entity.Cart;
import com.zepto.cart.service.CartService;
import com.zepto.category.entity.Category;
import com.zepto.common.exception.AccessDeniedBusinessException;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InsufficientStockException;
import com.zepto.common.exception.InvalidStateTransitionException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.idempotency.IdempotencyService;
import com.zepto.common.web.PageResponse;
import com.zepto.coupon.dto.AppliedCoupon;
import com.zepto.coupon.service.CouponService;
import com.zepto.inventory.dto.StockLine;
import com.zepto.inventory.service.InventoryService;
import com.zepto.order.dto.OrderResponse;
import com.zepto.order.dto.OrderSummaryResponse;
import com.zepto.order.dto.PlaceOrderRequest;
import com.zepto.order.entity.Order;
import com.zepto.order.entity.OrderItem;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.event.OrderCancelledEvent;
import com.zepto.order.event.OrderPlacedEvent;
import com.zepto.order.event.OrderStatusChangedEvent;
import com.zepto.order.mapper.OrderMapper;
import com.zepto.order.repository.OrderRepository;
import com.zepto.order.service.OrderNumberGenerator;
import com.zepto.order.service.OrderProperties;
import com.zepto.product.entity.Product;
import com.zepto.product.service.ProductService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.support.Entities;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.service.VendorService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/** Unit tests for {@link OrderServiceImpl}. */
@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-06-15T10:00:00Z");
  private static final Long CUSTOMER_ID = 7L;
  private static final AuthenticatedUser ADMIN =
      new AuthenticatedUser(1L, "admin@zepto.com", UserRole.ADMIN);
  private static final AuthenticatedUser VENDOR_USER =
      new AuthenticatedUser(2L, "vendor@zepto.com", UserRole.VENDOR);

  @Mock private OrderRepository orderRepository;
  @Mock private CartService cartService;
  @Mock private AddressService addressService;
  @Mock private ProductService productService;
  @Mock private InventoryService inventoryService;
  @Mock private CouponService couponService;
  @Mock private VendorService vendorService;
  @Mock private IdempotencyService idempotencyService;
  @Mock private OrderNumberGenerator orderNumberGenerator;
  @Mock private OrderMapper orderMapper;
  @Mock private ApplicationEventPublisher events;

  private SimpleMeterRegistry meterRegistry;
  private OrderServiceImpl service;

  @BeforeEach
  void setUp() {
    meterRegistry = new SimpleMeterRegistry();
    OrderProperties properties = new OrderProperties(Duration.ofMinutes(15), 50);
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    service =
        new OrderServiceImpl(
            orderRepository,
            cartService,
            addressService,
            productService,
            inventoryService,
            couponService,
            vendorService,
            idempotencyService,
            orderNumberGenerator,
            properties,
            orderMapper,
            events,
            meterRegistry,
            clock);
  }

  @Test
  @DisplayName("placeOrder reserves stock, redeems coupon, clears cart, and publishes event")
  void placeOrder_validCartWithCoupon_succeeds() {
    User user = customer();
    Product milk = product(10L, "Milk", new BigDecimal("100.00"));
    Cart cart = new Cart(user);
    cart.addItem(milk, 2);
    Address address = address(user);
    PlaceOrderRequest request = new PlaceOrderRequest(12L, "SAVE30");

    when(idempotencyService.findExisting(CUSTOMER_ID, "PLACE_ORDER", "key-1"))
        .thenReturn(Optional.empty());
    when(cartService.requireNonEmptyCart(CUSTOMER_ID)).thenReturn(cart);
    when(addressService.requireOwned(CUSTOMER_ID, 12L)).thenReturn(address);
    when(orderNumberGenerator.next()).thenReturn("ZPT-20260615-001");
    when(orderRepository.save(any(Order.class)))
        .thenAnswer(inv -> Entities.withId(inv.getArgument(0), 500L));
    when(couponService.redeem("SAVE30", CUSTOMER_ID, 500L, new BigDecimal("200.00")))
        .thenReturn(new AppliedCoupon("SAVE30", new BigDecimal("30.00")));
    OrderResponse expected = orderResponse(500L, OrderStatus.PENDING_PAYMENT);
    when(orderMapper.toResponse(any(Order.class))).thenReturn(expected);

    OrderResponse result = service.placeOrder(CUSTOMER_ID, request, "key-1");

    assertThat(result).isEqualTo(expected);
    assertThat(cart.isEmpty()).isTrue();
    verify(productService).requirePurchasable(10L);
    verify(inventoryService).reserve(List.of(new StockLine(10L, 2)));
    verify(idempotencyService).record(CUSTOMER_ID, "PLACE_ORDER", "key-1", 500L);

    ArgumentCaptor<OrderPlacedEvent> eventCaptor = ArgumentCaptor.forClass(OrderPlacedEvent.class);
    verify(events).publishEvent(eventCaptor.capture());
    assertThat(eventCaptor.getValue().orderId()).isEqualTo(500L);
    assertThat(eventCaptor.getValue().totalAmount()).isEqualByComparingTo("170.00");
    assertThat(meterRegistry.counter(OrderServiceImpl.ORDERS_PLACED).count()).isEqualTo(1.0);
  }

  @Test
  @DisplayName("placeOrder replays existing order when idempotency key already exists")
  void placeOrder_idempotencyReplay_returnsExistingOrder() {
    Order existing = order(500L, OrderStatus.PENDING_PAYMENT);
    OrderResponse mapped = orderResponse(500L, OrderStatus.PENDING_PAYMENT);
    when(idempotencyService.findExisting(CUSTOMER_ID, "PLACE_ORDER", "key-1"))
        .thenReturn(Optional.of(500L));
    when(orderRepository.findByIdAndUserId(500L, CUSTOMER_ID)).thenReturn(Optional.of(existing));
    when(orderMapper.toResponse(existing)).thenReturn(mapped);

    OrderResponse result =
        service.placeOrder(CUSTOMER_ID, new PlaceOrderRequest(12L, null), "key-1");

    assertThat(result).isEqualTo(mapped);
    verifyNoInteractions(cartService, inventoryService, couponService, events);
    verify(orderRepository, never()).save(any());
  }

  @Test
  @DisplayName("placeOrder fails with CART_EMPTY when cart is empty")
  void placeOrder_emptyCart_throwsCartEmpty() {
    when(idempotencyService.findExisting(CUSTOMER_ID, "PLACE_ORDER", "key-2"))
        .thenReturn(Optional.empty());
    when(cartService.requireNonEmptyCart(CUSTOMER_ID))
        .thenThrow(new BusinessException(ErrorCode.CART_EMPTY, "Your cart is empty"));

    assertThatThrownBy(
            () -> service.placeOrder(CUSTOMER_ID, new PlaceOrderRequest(12L, null), "key-2"))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.CART_EMPTY);
    verifyNoInteractions(inventoryService, orderRepository);
  }

  @Test
  @DisplayName("placeOrder aborts without saving order when inventory reservation fails")
  void placeOrder_insufficientStock_throwsAndDoesNotSaveOrder() {
    User user = customer();
    Cart cart = new Cart(user);
    cart.addItem(product(10L, "Milk", new BigDecimal("60.00")), 5);
    when(idempotencyService.findExisting(CUSTOMER_ID, "PLACE_ORDER", "key-3"))
        .thenReturn(Optional.empty());
    when(cartService.requireNonEmptyCart(CUSTOMER_ID)).thenReturn(cart);
    when(addressService.requireOwned(CUSTOMER_ID, 12L)).thenReturn(address(user));
    doThrow(new InsufficientStockException("Milk", 5, 2))
        .when(inventoryService)
        .reserve(List.of(new StockLine(10L, 5)));

    assertThatThrownBy(
            () -> service.placeOrder(CUSTOMER_ID, new PlaceOrderRequest(12L, null), "key-3"))
        .isInstanceOf(InsufficientStockException.class);
    verify(orderRepository, never()).save(any());
    assertThat(cart.isEmpty()).isFalse();
  }

  @Test
  @DisplayName("listMine returns paginated summaries for the customer")
  void listMine_returnsMappedPage() {
    Pageable pageable = PageRequest.of(0, 10);
    Order order = order(500L, OrderStatus.CONFIRMED);
    OrderSummaryResponse summary =
        new OrderSummaryResponse(
            500L, "ZPT-1", OrderStatus.CONFIRMED, new BigDecimal("200.00"), NOW);
    when(orderRepository.findByUserId(CUSTOMER_ID, pageable))
        .thenReturn(new PageImpl<>(List.of(order), pageable, 1));
    when(orderMapper.toSummary(order)).thenReturn(summary);

    PageResponse<OrderSummaryResponse> page = service.listMine(CUSTOMER_ID, pageable);

    assertThat(page.content()).containsExactly(summary);
  }

  @Test
  @DisplayName("getMine throws ResourceNotFoundException when order belongs to another user")
  void getMine_wrongOwner_throwsResourceNotFound() {
    when(orderRepository.findByIdAndUserId(500L, CUSTOMER_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getMine(CUSTOMER_ID, 500L))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName(
      "cancelMine on unpaid order releases stock, releases coupon, and sets default reason")
  void cancelMine_unpaidOrder_releasesStockAndPublishesEvents() {
    Order order = order(500L, OrderStatus.PENDING_PAYMENT);
    OrderResponse mapped = orderResponse(500L, OrderStatus.CANCELLED);
    when(orderRepository.findByIdAndUserId(500L, CUSTOMER_ID)).thenReturn(Optional.of(order));
    when(orderMapper.toResponse(order)).thenReturn(mapped);

    OrderResponse result = service.cancelMine(CUSTOMER_ID, 500L, "   ");

    assertThat(result).isEqualTo(mapped);
    assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    assertThat(order.getCancellationReason()).isEqualTo("Cancelled by customer");
    verify(inventoryService).release(List.of(new StockLine(10L, 2)));
    verify(inventoryService, never()).restock(any());
    verify(couponService).releaseRedemption(500L);
    verify(events).publishEvent(new OrderCancelledEvent(500L, false));
    assertThat(meterRegistry.counter(OrderServiceImpl.ORDERS_CANCELLED).count()).isEqualTo(1.0);
  }

  @Test
  @DisplayName("cancelMine on paid order restocks inventory and flags refund required")
  void cancelMine_paidOrder_restocksInventoryAndRequestsRefund() {
    Order order = order(500L, OrderStatus.CONFIRMED);
    OrderResponse mapped = orderResponse(500L, OrderStatus.CANCELLED);
    when(orderRepository.findByIdAndUserId(500L, CUSTOMER_ID)).thenReturn(Optional.of(order));
    when(orderMapper.toResponse(order)).thenReturn(mapped);

    service.cancelMine(CUSTOMER_ID, 500L, "Changed mind");

    assertThat(order.getCancellationReason()).isEqualTo("Changed mind");
    verify(inventoryService).restock(List.of(new StockLine(10L, 2)));
    verify(inventoryService, never()).release(any());
    verify(events).publishEvent(new OrderCancelledEvent(500L, true));
  }

  @Test
  @DisplayName("cancelMine rejects cancellation once order is out for delivery")
  void cancelMine_outForDelivery_throwsInvalidStateTransition() {
    Order order = order(500L, OrderStatus.OUT_FOR_DELIVERY);
    when(orderRepository.findByIdAndUserId(500L, CUSTOMER_ID)).thenReturn(Optional.of(order));

    assertThatThrownBy(() -> service.cancelMine(CUSTOMER_ID, 500L, "Too late"))
        .isInstanceOf(InvalidStateTransitionException.class);
    verifyNoInteractions(inventoryService, couponService, events);
  }

  @Test
  @DisplayName("listForStaff as admin searches all orders")
  void listForStaff_asAdmin_searchesAllOrders() {
    Pageable pageable = PageRequest.of(0, 10);
    Order order = order(500L, OrderStatus.PACKED);
    OrderSummaryResponse summary =
        new OrderSummaryResponse(500L, "ZPT-1", OrderStatus.PACKED, new BigDecimal("200.00"), NOW);
    when(orderRepository.search(OrderStatus.PACKED, pageable))
        .thenReturn(new PageImpl<>(List.of(order), pageable, 1));
    when(orderMapper.toSummary(order)).thenReturn(summary);

    PageResponse<OrderSummaryResponse> page =
        service.listForStaff(ADMIN, OrderStatus.PACKED, pageable);

    assertThat(page.content()).containsExactly(summary);
    verifyNoInteractions(vendorService);
  }

  @Test
  @DisplayName("listForStaff as vendor queries only orders containing vendor products")
  void listForStaff_asVendor_scopesToVendorOrders() {
    Pageable pageable = PageRequest.of(0, 10);
    Vendor vendor = activeVendor(42L);
    Order order = order(500L, OrderStatus.CONFIRMED);
    OrderSummaryResponse summary =
        new OrderSummaryResponse(
            500L, "ZPT-1", OrderStatus.CONFIRMED, new BigDecimal("200.00"), NOW);
    when(vendorService.requireActiveVendor(VENDOR_USER.id())).thenReturn(vendor);
    when(orderRepository.findForVendor(42L, OrderStatus.CONFIRMED, pageable))
        .thenReturn(new PageImpl<>(List.of(order), pageable, 1));
    when(orderMapper.toSummary(order)).thenReturn(summary);

    PageResponse<OrderSummaryResponse> page =
        service.listForStaff(VENDOR_USER, OrderStatus.CONFIRMED, pageable);

    assertThat(page.content()).containsExactly(summary);
  }

  @Test
  @DisplayName("getForStaff throws ResourceNotFoundException when vendor has no items in order")
  void getForStaff_vendorNotInOrder_throwsResourceNotFound() {
    Order order = order(500L, OrderStatus.CONFIRMED);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));
    when(vendorService.requireActiveVendor(VENDOR_USER.id())).thenReturn(activeVendor(42L));
    when(orderRepository.containsVendor(500L, 42L)).thenReturn(false);

    assertThatThrownBy(() -> service.getForStaff(VENDOR_USER, 500L))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("updateStatusAsStaff allows admin to transition PAYMENT_SUCCESS to CONFIRMED")
  void updateStatusAsStaff_adminTransitionsToConfirmed_succeeds() {
    Order order = order(500L, OrderStatus.PAYMENT_SUCCESS);
    OrderResponse mapped = orderResponse(500L, OrderStatus.CONFIRMED);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));
    when(orderMapper.toResponse(order)).thenReturn(mapped);

    OrderResponse result = service.updateStatusAsStaff(ADMIN, 500L, OrderStatus.CONFIRMED);

    assertThat(result).isEqualTo(mapped);
    assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    verify(events).publishEvent(any(OrderStatusChangedEvent.class));
  }

  @Test
  @DisplayName("updateStatusAsStaff runs full cancel flow when admin cancels an order")
  void updateStatusAsStaff_adminCancelsOrder_delegatesToCancelFlow() {
    Order order = order(500L, OrderStatus.CONFIRMED);
    OrderResponse mapped = orderResponse(500L, OrderStatus.CANCELLED);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));
    when(orderMapper.toResponse(order)).thenReturn(mapped);

    service.updateStatusAsStaff(ADMIN, 500L, OrderStatus.CANCELLED);

    assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    assertThat(order.getCancellationReason()).isEqualTo("Cancelled by staff");
    verify(inventoryService).restock(List.of(new StockLine(10L, 2)));
    verify(events).publishEvent(new OrderCancelledEvent(500L, true));
  }

  @Test
  @DisplayName("updateStatusAsStaff denies vendor attempting a disallowed target status")
  void updateStatusAsStaff_vendorAttemptsDelivered_throwsAccessDenied() {
    Order order = order(500L, OrderStatus.OUT_FOR_DELIVERY);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));
    when(vendorService.requireActiveVendor(VENDOR_USER.id())).thenReturn(activeVendor(42L));
    when(orderRepository.containsVendor(500L, 42L)).thenReturn(true);

    assertThatThrownBy(() -> service.updateStatusAsStaff(VENDOR_USER, 500L, OrderStatus.DELIVERED))
        .isInstanceOf(AccessDeniedBusinessException.class);
  }

  @Test
  @DisplayName("updateStatusAsStaff throws InvalidStateTransitionException on illegal transition")
  void updateStatusAsStaff_invalidTransition_throwsInvalidStateTransition() {
    Order order = order(500L, OrderStatus.PENDING_PAYMENT);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));

    assertThatThrownBy(() -> service.updateStatusAsStaff(ADMIN, 500L, OrderStatus.DELIVERED))
        .isInstanceOf(InvalidStateTransitionException.class);
  }

  @Test
  @DisplayName("markPaid commits stock and moves PENDING_PAYMENT order to PAYMENT_SUCCESS")
  void markPaid_pendingPaymentOrder_commitsStockAndTransitions() {
    Order order = order(500L, OrderStatus.PENDING_PAYMENT);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));

    service.markPaid(500L);

    assertThat(order.getStatus()).isEqualTo(OrderStatus.PAYMENT_SUCCESS);
    verify(inventoryService).commit(List.of(new StockLine(10L, 2)));
    verify(events).publishEvent(any(OrderStatusChangedEvent.class));
  }

  @Test
  @DisplayName("markPaid is a no-op when order is already paid")
  void markPaid_alreadyPaidOrder_isIdempotentNoOp() {
    Order order = order(500L, OrderStatus.PAYMENT_SUCCESS);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));

    service.markPaid(500L);

    verifyNoInteractions(inventoryService, events);
  }

  @Test
  @DisplayName("markPaymentFailed releases stock and coupon and marks order PAYMENT_FAILED")
  void markPaymentFailed_pendingPaymentOrder_releasesStockAndCoupon() {
    Order order = order(500L, OrderStatus.PENDING_PAYMENT);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));

    service.markPaymentFailed(500L, "Card declined");

    assertThat(order.getStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
    verify(inventoryService).release(List.of(new StockLine(10L, 2)));
    verify(couponService).releaseRedemption(500L);
    verify(events).publishEvent(any(OrderStatusChangedEvent.class));
  }

  @Test
  @DisplayName("markPaymentFailed ignores orders that are no longer PENDING_PAYMENT")
  void markPaymentFailed_nonPendingOrder_isNoOp() {
    Order order = order(500L, OrderStatus.PAYMENT_SUCCESS);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));

    service.markPaymentFailed(500L, "Late failure");

    verifyNoInteractions(inventoryService, couponService, events);
  }

  @Test
  @DisplayName("markRefunded transitions CANCELLED order to REFUNDED")
  void markRefunded_cancelledOrder_transitionsToRefunded() {
    Order order = order(500L, OrderStatus.CANCELLED);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));

    service.markRefunded(500L);

    assertThat(order.getStatus()).isEqualTo(OrderStatus.REFUNDED);
    verify(events).publishEvent(any(OrderStatusChangedEvent.class));
  }

  @Test
  @DisplayName("markRefunded is a no-op when order is not CANCELLED")
  void markRefunded_nonCancelledOrder_isNoOp() {
    Order order = order(500L, OrderStatus.CONFIRMED);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));

    service.markRefunded(500L);

    assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    verifyNoInteractions(events);
  }

  @Test
  @DisplayName("advanceForDelivery moves order to DELIVERED and records deliveredAt")
  void advanceForDelivery_validDeliveryStatus_transitionsAndSetsDeliveredAt() {
    Order order = order(500L, OrderStatus.OUT_FOR_DELIVERY);
    when(orderRepository.findWithItemsById(500L)).thenReturn(Optional.of(order));

    service.advanceForDelivery(500L, OrderStatus.DELIVERED);

    assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
    assertThat(order.getDeliveredAt()).isEqualTo(NOW);
    verify(events).publishEvent(any(OrderStatusChangedEvent.class));
  }

  @Test
  @DisplayName("advanceForDelivery rejects non-delivery statuses")
  void advanceForDelivery_nonDeliveryStatus_throwsBusinessException() {
    assertThatThrownBy(() -> service.advanceForDelivery(500L, OrderStatus.CONFIRMED))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
    verifyNoInteractions(orderRepository);
  }

  @Test
  @DisplayName("expireUnpaidOrders marks each expired order failed and returns count")
  void expireUnpaidOrders_expiresAllFoundOrdersAndReturnsCount() {
    Order o1 = order(501L, OrderStatus.PENDING_PAYMENT);
    Order o2 = order(502L, OrderStatus.PENDING_PAYMENT);
    when(orderRepository.findExpiredIds(
            eq(OrderStatus.PENDING_PAYMENT), eq(NOW), eq(PageRequest.of(0, 50))))
        .thenReturn(List.of(501L, 502L));
    when(orderRepository.findWithItemsById(501L)).thenReturn(Optional.of(o1));
    when(orderRepository.findWithItemsById(502L)).thenReturn(Optional.of(o2));

    int expired = service.expireUnpaidOrders();

    assertThat(expired).isEqualTo(2);
    assertThat(o1.getStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
    assertThat(o2.getStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
  }

  private static User customer() {
    return Entities.withId(
        User.builder()
            .firstName("Asha")
            .lastName("Rao")
            .email("asha@zepto.com")
            .passwordHash("hash")
            .phone("9876543210")
            .role(UserRole.USER)
            .build(),
        CUSTOMER_ID);
  }

  private static Product product(Long id, String name, BigDecimal price) {
    Category category =
        Entities.withId(
            Category.builder().name("Dairy").imageUrl("https://cdn.zepto.com/dairy.png").build(),
            1L);
    return Entities.withId(
        Product.builder().name(name).price(price).unit("1 L").category(category).build(), id);
  }

  private static Address address(User user) {
    return Entities.withId(
        Address.builder()
            .user(user)
            .fullName("Asha Rao")
            .phoneNumber("9876543210")
            .houseNumber("42B")
            .street("MG Road")
            .city("Bengaluru")
            .state("Karnataka")
            .pincode("560001")
            .addressType(AddressType.HOME)
            .build(),
        12L);
  }

  private static Order order(Long id, OrderStatus targetStatus) {
    User user = customer();
    Order order =
        Entities.withId(
            Order.builder()
                .orderNumber("ZPT-20260615-001")
                .user(user)
                .recipientName("Asha Rao")
                .deliveryAddress("42B, MG Road, Bengaluru, Karnataka - 560001")
                .contactNumber("9876543210")
                .paymentDueAt(NOW.plus(Duration.ofMinutes(15)))
                .build(),
            id);
    Product milk = product(10L, "Milk", new BigDecimal("100.00"));
    order.addItem(
        OrderItem.builder()
            .product(milk)
            .productName("Milk")
            .quantity(2)
            .price(new BigDecimal("100.00"))
            .build());
    order.applyTotals(new BigDecimal("200.00"), BigDecimal.ZERO);
    advanceTo(order, targetStatus);
    return order;
  }

  private static void advanceTo(Order order, OrderStatus targetStatus) {
    switch (targetStatus) {
      case PENDING_PAYMENT -> {
        // initial state
      }
      case PAYMENT_SUCCESS -> order.transitionTo(OrderStatus.PAYMENT_SUCCESS, NOW);
      case PAYMENT_FAILED -> order.transitionTo(OrderStatus.PAYMENT_FAILED, NOW);
      case CONFIRMED -> {
        order.transitionTo(OrderStatus.PAYMENT_SUCCESS, NOW);
        order.transitionTo(OrderStatus.CONFIRMED, NOW);
      }
      case PACKED -> {
        order.transitionTo(OrderStatus.PAYMENT_SUCCESS, NOW);
        order.transitionTo(OrderStatus.CONFIRMED, NOW);
        order.transitionTo(OrderStatus.PACKED, NOW);
      }
      case OUT_FOR_DELIVERY -> {
        order.transitionTo(OrderStatus.PAYMENT_SUCCESS, NOW);
        order.transitionTo(OrderStatus.CONFIRMED, NOW);
        order.transitionTo(OrderStatus.PACKED, NOW);
        order.transitionTo(OrderStatus.OUT_FOR_DELIVERY, NOW);
      }
      case DELIVERED -> {
        order.transitionTo(OrderStatus.PAYMENT_SUCCESS, NOW);
        order.transitionTo(OrderStatus.CONFIRMED, NOW);
        order.transitionTo(OrderStatus.PACKED, NOW);
        order.transitionTo(OrderStatus.OUT_FOR_DELIVERY, NOW);
        order.transitionTo(OrderStatus.DELIVERED, NOW);
      }
      case CANCELLED -> order.cancel("Cancelled", NOW);
      case REFUNDED -> {
        order.cancel("Cancelled", NOW);
        order.transitionTo(OrderStatus.REFUNDED, NOW);
      }
      default -> throw new IllegalArgumentException("Unexpected status: " + targetStatus);
    }
  }

  private static OrderResponse orderResponse(Long id, OrderStatus status) {
    return new OrderResponse(
        id,
        "ZPT-20260615-001",
        status,
        List.of(),
        new BigDecimal("200.00"),
        BigDecimal.ZERO,
        new BigDecimal("200.00"),
        null,
        "Asha Rao",
        "42B, MG Road",
        "9876543210",
        null,
        null,
        NOW.plus(Duration.ofMinutes(15)),
        NOW,
        null,
        null,
        null);
  }

  private static Vendor activeVendor(Long vendorId) {
    User owner =
        Entities.withId(
            User.builder()
                .firstName("Raj")
                .lastName("Store")
                .email("vendor@zepto.com")
                .passwordHash("hash")
                .phone("9876543211")
                .role(UserRole.VENDOR)
                .build(),
            VENDOR_USER.id());
    return Entities.withId(
        Vendor.builder()
            .shopName("Fresh Mart")
            .gstNumber("29ABCDE1234F1Z5")
            .businessType(BusinessType.GROCERY)
            .user(owner)
            .build(),
        vendorId);
  }
}

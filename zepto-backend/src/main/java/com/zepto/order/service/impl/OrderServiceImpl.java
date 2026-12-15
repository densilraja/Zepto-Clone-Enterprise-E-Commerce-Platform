package com.zepto.order.service.impl;

import com.zepto.address.entity.Address;
import com.zepto.address.service.AddressService;
import com.zepto.cart.entity.Cart;
import com.zepto.cart.entity.CartItem;
import com.zepto.cart.service.CartService;
import com.zepto.common.exception.AccessDeniedBusinessException;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.idempotency.IdempotencyService;
import com.zepto.common.money.MoneyUtils;
import com.zepto.common.web.PageResponse;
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
import com.zepto.order.service.OrderService;
import com.zepto.product.entity.Product;
import com.zepto.product.service.ProductService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.service.VendorService;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link OrderService}. See ADR 0004 for stock locking and ADR 0007 for numbering. */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

  static final String OPERATION_PLACE_ORDER = "PLACE_ORDER";
  static final String ORDERS_PLACED = "zepto.orders.placed";
  static final String ORDERS_CANCELLED = "zepto.orders.cancelled";

  /** Transitions an administrator may request through the status endpoint. */
  private static final Set<OrderStatus> ADMIN_TARGETS =
      EnumSet.of(
          OrderStatus.CONFIRMED,
          OrderStatus.PACKED,
          OrderStatus.OUT_FOR_DELIVERY,
          OrderStatus.DELIVERED,
          OrderStatus.CANCELLED);

  /** Transitions a vendor may request. */
  private static final Set<OrderStatus> VENDOR_TARGETS =
      EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.PACKED);

  private final OrderRepository orderRepository;
  private final CartService cartService;
  private final AddressService addressService;
  private final ProductService productService;
  private final InventoryService inventoryService;
  private final CouponService couponService;
  private final VendorService vendorService;
  private final IdempotencyService idempotencyService;
  private final OrderNumberGenerator orderNumberGenerator;
  private final OrderProperties orderProperties;
  private final OrderMapper orderMapper;
  private final ApplicationEventPublisher events;
  private final MeterRegistry meterRegistry;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional
  public OrderResponse placeOrder(
      Long customerId, PlaceOrderRequest request, String idempotencyKey) {
    var previous =
        idempotencyService.findExisting(customerId, OPERATION_PLACE_ORDER, idempotencyKey);
    if (previous.isPresent()) {
      log.info("Idempotent replay of order {} for user {}", previous.get(), customerId);
      return getMine(customerId, previous.get());
    }
    Cart cart = cartService.requireNonEmptyCart(customerId);
    Address address = addressService.requireOwned(customerId, request.addressId());
    List<StockLine> lines = cart.getItems().stream().map(OrderServiceImpl::toStockLine).toList();
    cart.getItems().forEach(i -> productService.requirePurchasable(i.getProduct().getId()));
    inventoryService.reserve(lines);

    Order order = newOrder(cart.getUser(), address);
    cart.getItems().forEach(item -> order.addItem(toOrderItem(item)));
    BigDecimal subtotal =
        order.getItems().stream()
            .map(OrderItem::getTotalPrice)
            .reduce(MoneyUtils.ZERO, BigDecimal::add);
    orderRepository.save(order);

    BigDecimal discount = MoneyUtils.ZERO;
    String couponCode = request.couponCode() != null ? request.couponCode() : cart.getCouponCode();
    if (couponCode != null && !couponCode.isBlank()) {
      var applied = couponService.redeem(couponCode, customerId, order.getId(), subtotal);
      discount = applied.discount();
      order.setCouponCode(applied.code());
    }
    order.applyTotals(MoneyUtils.normalize(subtotal), discount);
    cart.clear();
    idempotencyService.record(customerId, OPERATION_PLACE_ORDER, idempotencyKey, order.getId());

    User user = cart.getUser();
    events.publishEvent(
        new OrderPlacedEvent(
            order.getId(),
            order.getOrderNumber(),
            customerId,
            user.getEmail(),
            user.getPhone(),
            order.getTotalAmount()));
    meterRegistry.counter(ORDERS_PLACED).increment();
    log.info(
        "Order {} placed by user {} for {}",
        order.getOrderNumber(),
        customerId,
        order.getTotalAmount());
    return orderMapper.toResponse(order);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<OrderSummaryResponse> listMine(Long customerId, Pageable pageable) {
    return PageResponse.from(
        orderRepository.findByUserId(customerId, pageable), orderMapper::toSummary);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public OrderResponse getMine(Long customerId, Long orderId) {
    return orderMapper.toResponse(loadOwned(customerId, orderId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public OrderResponse cancelMine(Long customerId, Long orderId, String reason) {
    Order order = loadOwned(customerId, orderId);
    cancel(order, reason == null || reason.isBlank() ? "Cancelled by customer" : reason.trim());
    return orderMapper.toResponse(order);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<OrderSummaryResponse> listForStaff(
      AuthenticatedUser actor, OrderStatus status, Pageable pageable) {
    if (actor.isAdmin()) {
      return PageResponse.from(orderRepository.search(status, pageable), orderMapper::toSummary);
    }
    Long vendorId = vendorService.requireActiveVendor(actor.id()).getId();
    return PageResponse.from(
        orderRepository.findForVendor(vendorId, status, pageable), orderMapper::toSummary);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public OrderResponse getForStaff(AuthenticatedUser actor, Long orderId) {
    return orderMapper.toResponse(loadForStaff(actor, orderId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public OrderResponse updateStatusAsStaff(
      AuthenticatedUser actor, Long orderId, OrderStatus status) {
    Order order = loadForStaff(actor, orderId);
    Set<OrderStatus> allowed = actor.role() == UserRole.ADMIN ? ADMIN_TARGETS : VENDOR_TARGETS;
    if (!allowed.contains(status)) {
      throw new AccessDeniedBusinessException("Your role cannot move an order to " + status);
    }
    if (status == OrderStatus.CANCELLED) {
      cancel(order, "Cancelled by staff");
    } else {
      transition(order, status);
    }
    log.info("User {} moved order {} to {}", actor.id(), order.getOrderNumber(), status);
    return orderMapper.toResponse(order);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void markPaid(Long orderId) {
    Order order = require(orderId);
    if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
      log.info(
          "Order {} already {}; ignoring payment success",
          order.getOrderNumber(),
          order.getStatus());
      return;
    }
    inventoryService.commit(stockLines(order));
    transition(order, OrderStatus.PAYMENT_SUCCESS);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void markPaymentFailed(Long orderId, String reason) {
    Order order = require(orderId);
    if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
      log.info(
          "Order {} already {}; ignoring payment failure",
          order.getOrderNumber(),
          order.getStatus());
      return;
    }
    inventoryService.release(stockLines(order));
    couponService.releaseRedemption(orderId);
    transition(order, OrderStatus.PAYMENT_FAILED);
    log.warn("Order {} payment failed: {}", order.getOrderNumber(), reason);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void markRefunded(Long orderId) {
    Order order = require(orderId);
    if (order.getStatus() == OrderStatus.CANCELLED) {
      transition(order, OrderStatus.REFUNDED);
    }
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void advanceForDelivery(Long orderId, OrderStatus status) {
    if (status != OrderStatus.OUT_FOR_DELIVERY && status != OrderStatus.DELIVERED) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION, "Not a delivery status: " + status);
    }
    Order order = require(orderId);
    if (order.getStatus() != status) {
      transition(order, status);
    }
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Order require(Long orderId) {
    return orderRepository
        .findWithItemsById(orderId)
        .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public int expireUnpaidOrders() {
    List<Long> ids =
        orderRepository.findExpiredIds(
            OrderStatus.PENDING_PAYMENT,
            clock.instant(),
            PageRequest.of(0, orderProperties.expiryBatchSize()));
    ids.forEach(id -> markPaymentFailed(id, "Payment window expired"));
    if (!ids.isEmpty()) {
      log.info("Expired {} unpaid order(s)", ids.size());
    }
    return ids.size();
  }

  /**
   * Cancels an order, returning stock and coupon, and requests a refund for paid orders.
   *
   * @param order the order
   * @param reason cancellation reason
   */
  private void cancel(Order order, String reason) {
    OrderStatus previous = order.getStatus();
    boolean paid = previous.isPaid();
    order.cancel(reason, clock.instant());
    if (paid) {
      inventoryService.restock(stockLines(order));
    } else {
      inventoryService.release(stockLines(order));
    }
    couponService.releaseRedemption(order.getId());
    publishStatusChange(order, previous);
    events.publishEvent(new OrderCancelledEvent(order.getId(), paid));
    meterRegistry.counter(ORDERS_CANCELLED).increment();
    log.info("Order {} cancelled from {} (refund: {})", order.getOrderNumber(), previous, paid);
  }

  /**
   * Applies a transition and publishes the change.
   *
   * @param order the order
   * @param next target status
   */
  private void transition(Order order, OrderStatus next) {
    OrderStatus previous = order.getStatus();
    order.transitionTo(next, clock.instant());
    publishStatusChange(order, previous);
  }

  /**
   * Publishes an {@link OrderStatusChangedEvent}.
   *
   * @param order the order
   * @param previous previous status
   */
  private void publishStatusChange(Order order, OrderStatus previous) {
    User user = order.getUser();
    events.publishEvent(
        new OrderStatusChangedEvent(
            order.getId(),
            order.getOrderNumber(),
            user.getEmail(),
            user.getPhone(),
            previous,
            order.getStatus()));
  }

  /**
   * Loads one of the customer's orders or fails with 404.
   *
   * @param customerId owner
   * @param orderId order id
   * @return the order
   */
  private Order loadOwned(Long customerId, Long orderId) {
    return orderRepository
        .findByIdAndUserId(orderId, customerId)
        .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));
  }

  /**
   * Loads an order visible to a staff member or fails with 404.
   *
   * @param actor administrator or vendor
   * @param orderId order id
   * @return the order
   */
  private Order loadForStaff(AuthenticatedUser actor, Long orderId) {
    Order order = require(orderId);
    if (!actor.isAdmin()) {
      Long vendorId = vendorService.requireActiveVendor(actor.id()).getId();
      if (!orderRepository.containsVendor(orderId, vendorId)) {
        throw ResourceNotFoundException.of("Order", orderId);
      }
    }
    return order;
  }

  /**
   * Creates the order shell from the customer and address snapshot.
   *
   * @param user customer
   * @param address delivery address
   * @return the order
   */
  private Order newOrder(User user, Address address) {
    Instant now = clock.instant();
    return Order.builder()
        .orderNumber(orderNumberGenerator.next())
        .user(user)
        .recipientName(address.getFullName())
        .deliveryAddress(address.toSingleLine())
        .contactNumber(address.getPhoneNumber())
        .deliveryLatitude(address.getLatitude())
        .deliveryLongitude(address.getLongitude())
        .paymentDueAt(now.plus(orderProperties.paymentTimeout()))
        .build();
  }

  /**
   * Converts a cart line to an order line with a price snapshot.
   *
   * @param item cart line
   * @return order line
   */
  private static OrderItem toOrderItem(CartItem item) {
    Product product = item.getProduct();
    return OrderItem.builder()
        .product(product)
        .productName(product.getName())
        .vendorId(product.getVendor() == null ? null : product.getVendor().getId())
        .quantity(item.getQuantity())
        .price(MoneyUtils.normalize(product.getEffectivePrice()))
        .build();
  }

  /**
   * Converts a cart line to a stock line.
   *
   * @param item cart line
   * @return stock line
   */
  private static StockLine toStockLine(CartItem item) {
    return new StockLine(item.getProduct().getId(), item.getQuantity());
  }

  /**
   * Returns the stock lines of an order.
   *
   * @param order the order
   * @return stock lines
   */
  private static List<StockLine> stockLines(Order order) {
    return order.getItems().stream()
        .map(i -> new StockLine(i.getProduct().getId(), i.getQuantity()))
        .toList();
  }
}

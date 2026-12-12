package com.zepto.order.service;

import com.zepto.common.web.PageResponse;
import com.zepto.order.dto.OrderResponse;
import com.zepto.order.dto.OrderSummaryResponse;
import com.zepto.order.dto.PlaceOrderRequest;
import com.zepto.order.entity.Order;
import com.zepto.order.entity.OrderStatus;
import com.zepto.security.AuthenticatedUser;
import org.springframework.data.domain.Pageable;

/** Order placement, queries, status changes and the payment hooks. */
public interface OrderService {

  /**
   * Places an order for the authenticated customer using the items currently in their cart.
   *
   * <p>The whole operation runs in a single transaction: stock is reserved for every cart line
   * under a row lock, the coupon (if any) is redeemed, the order is persisted in {@link
   * OrderStatus#PENDING_PAYMENT} and the cart is cleared. If any line cannot be reserved, nothing
   * is changed. Retrying with the same {@code Idempotency-Key} returns the first order.
   *
   * @param customerId id of the authenticated customer, taken from the security context
   * @param request delivery address id and optional coupon code; must be valid
   * @param idempotencyKey optional client key
   * @return the created order with its line items and payable amount
   * @throws com.zepto.common.exception.ResourceNotFoundException if the address does not exist or
   *     belongs to someone else
   * @throws com.zepto.common.exception.InsufficientStockException if any product does not have
   *     enough available stock
   * @throws com.zepto.common.exception.CouponNotApplicableException if the coupon is expired,
   *     inactive or not eligible
   * @since 1.0.0
   */
  OrderResponse placeOrder(Long customerId, PlaceOrderRequest request, String idempotencyKey);

  /**
   * Lists the customer's orders, newest first.
   *
   * @param customerId current user
   * @param pageable page request
   * @return one page of orders
   */
  PageResponse<OrderSummaryResponse> listMine(Long customerId, Pageable pageable);

  /**
   * Returns one of the customer's orders.
   *
   * @param customerId current user
   * @param orderId order id
   * @return the order
   * @throws com.zepto.common.exception.ResourceNotFoundException if missing or not the customer's
   */
  OrderResponse getMine(Long customerId, Long orderId);

  /**
   * Cancels one of the customer's orders before it is out for delivery.
   *
   * @param customerId current user
   * @param orderId order id
   * @param reason optional reason
   * @return the cancelled order
   * @throws com.zepto.common.exception.InvalidStateTransitionException if it can no longer be
   *     cancelled (already cancelled, out for delivery, delivered)
   */
  OrderResponse cancelMine(Long customerId, Long orderId, String reason);

  /**
   * Lists orders for staff: every order for administrators, orders containing the vendor's products
   * for vendors.
   *
   * @param actor current administrator or vendor
   * @param status optional status filter
   * @param pageable page request
   * @return one page of orders
   */
  PageResponse<OrderSummaryResponse> listForStaff(
      AuthenticatedUser actor, OrderStatus status, Pageable pageable);

  /**
   * Returns an order for staff, with the same scoping as {@link #listForStaff}.
   *
   * @param actor current administrator or vendor
   * @param orderId order id
   * @return the order
   */
  OrderResponse getForStaff(AuthenticatedUser actor, Long orderId);

  /**
   * Moves an order to a new status on behalf of staff. Administrators may perform any legal
   * transition except payment ones; vendors may only confirm and pack orders that contain their
   * products.
   *
   * @param actor current administrator or vendor
   * @param orderId order id
   * @param status target status
   * @return the updated order
   * @throws com.zepto.common.exception.InvalidStateTransitionException if the transition is illegal
   * @throws com.zepto.common.exception.AccessDeniedBusinessException if the role may not make it
   */
  OrderResponse updateStatusAsStaff(AuthenticatedUser actor, Long orderId, OrderStatus status);

  /**
   * Payment hook: marks an unpaid order paid and commits its stock. Idempotent.
   *
   * @param orderId order id
   */
  void markPaid(Long orderId);

  /**
   * Payment hook: marks an unpaid order failed, releases its stock and coupon. Idempotent.
   *
   * @param orderId order id
   * @param reason failure reason
   */
  void markPaymentFailed(Long orderId, String reason);

  /**
   * Payment hook: marks a cancelled, paid order refunded. Idempotent.
   *
   * @param orderId order id
   */
  void markRefunded(Long orderId);

  /**
   * Delivery hook: moves an order to a delivery status.
   *
   * @param orderId order id
   * @param status {@code OUT_FOR_DELIVERY} or {@code DELIVERED}
   */
  void advanceForDelivery(Long orderId, OrderStatus status);

  /**
   * Loads an order entity for other modules.
   *
   * @param orderId order id
   * @return the order
   */
  Order require(Long orderId);

  /**
   * Fails unpaid orders whose payment deadline has passed. Called by the scheduler.
   *
   * @return number of orders expired
   */
  int expireUnpaidOrders();
}

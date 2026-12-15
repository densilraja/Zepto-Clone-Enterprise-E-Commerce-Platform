package com.zepto.order.dto;

import com.zepto.order.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * An order.
 *
 * @param id order id
 * @param orderNumber public order number
 * @param status status
 * @param items lines
 * @param subtotal sum of lines
 * @param discountAmount coupon discount
 * @param totalAmount amount payable
 * @param couponCode coupon used, may be {@code null}
 * @param recipientName recipient
 * @param deliveryAddress formatted address
 * @param contactNumber recipient phone
 * @param deliveryLatitude optional GPS latitude snapshot
 * @param deliveryLongitude optional GPS longitude snapshot
 * @param paymentDueAt payment deadline for unpaid orders
 * @param placedAt placement time
 * @param cancelledAt cancellation time
 * @param cancellationReason cancellation reason
 * @param deliveredAt delivery time
 */
public record OrderResponse(
    Long id,
    String orderNumber,
    OrderStatus status,
    List<OrderItemResponse> items,
    BigDecimal subtotal,
    BigDecimal discountAmount,
    BigDecimal totalAmount,
    String couponCode,
    String recipientName,
    String deliveryAddress,
    String contactNumber,
    BigDecimal deliveryLatitude,
    BigDecimal deliveryLongitude,
    Instant paymentDueAt,
    Instant placedAt,
    Instant cancelledAt,
    String cancellationReason,
    Instant deliveredAt) {

  /**
   * Makes the item list immutable.
   *
   * @param id order id
   * @param orderNumber public order number
   * @param status status
   * @param items lines
   * @param subtotal sum of lines
   * @param discountAmount coupon discount
   * @param totalAmount amount payable
   * @param couponCode coupon used, may be {@code null}
   * @param recipientName recipient
   * @param deliveryAddress formatted address
   * @param contactNumber recipient phone
   * @param deliveryLatitude optional GPS latitude snapshot
   * @param deliveryLongitude optional GPS longitude snapshot
   * @param paymentDueAt payment deadline for unpaid orders
   * @param placedAt placement time
   * @param cancelledAt cancellation time
   * @param cancellationReason cancellation reason
   * @param deliveredAt delivery time
   */
  public OrderResponse {
    items = items == null ? List.of() : List.copyOf(items);
  }
}

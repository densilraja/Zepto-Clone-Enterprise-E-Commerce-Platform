package com.zepto.order.event;

import com.zepto.order.entity.OrderStatus;

/**
 * Published whenever an order changes status; listeners act after commit.
 *
 * @param orderId order id
 * @param orderNumber order number
 * @param email customer email
 * @param phone customer phone
 * @param previous previous status
 * @param current new status
 */
public record OrderStatusChangedEvent(
    Long orderId,
    String orderNumber,
    String email,
    String phone,
    OrderStatus previous,
    OrderStatus current) {}

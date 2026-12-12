package com.zepto.order.event;

import java.math.BigDecimal;

/**
 * Published inside the placement transaction; listeners act after commit.
 *
 * @param orderId order id
 * @param orderNumber order number
 * @param userId customer id
 * @param email customer email
 * @param phone customer phone
 * @param totalAmount amount payable
 */
public record OrderPlacedEvent(
    Long orderId,
    String orderNumber,
    Long userId,
    String email,
    String phone,
    BigDecimal totalAmount) {}

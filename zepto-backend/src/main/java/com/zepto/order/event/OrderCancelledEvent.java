package com.zepto.order.event;

/**
 * Published when an order is cancelled; a paid order needs a refund after commit.
 *
 * @param orderId order id
 * @param refundRequired whether the order had been paid
 */
public record OrderCancelledEvent(Long orderId, boolean refundRequired) {}

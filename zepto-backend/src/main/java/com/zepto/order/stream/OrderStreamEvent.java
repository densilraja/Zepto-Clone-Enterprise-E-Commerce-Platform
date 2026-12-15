package com.zepto.order.stream;

import java.time.Instant;

/**
 * Live event pushed over Server-Sent Events (SSE) to subscribers watching an order.
 *
 * @param orderId order id
 * @param orderNumber human-readable order number
 * @param eventType SSE event name (e.g. {@code connected}, {@code order.status}, {@code
 *     payment.succeeded})
 * @param status latest order status
 * @param timestamp UTC event timestamp
 * @param detail short human-readable summary
 */
public record OrderStreamEvent(
    Long orderId,
    String orderNumber,
    String eventType,
    String status,
    Instant timestamp,
    String detail) {}

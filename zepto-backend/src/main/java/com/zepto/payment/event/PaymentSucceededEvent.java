package com.zepto.payment.event;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Published after a payment is verified or captured via webhook.
 *
 * @param paymentId internal payment id
 * @param orderId order id
 * @param orderNumber human-readable order number
 * @param email customer email address
 * @param amount paid amount
 * @param razorpayPaymentId gateway payment reference
 * @param paymentMethod payment method label (may be {@code null})
 * @param paidAt UTC timestamp when payment succeeded
 */
public record PaymentSucceededEvent(
    Long paymentId,
    Long orderId,
    String orderNumber,
    String email,
    BigDecimal amount,
    String razorpayPaymentId,
    String paymentMethod,
    Instant paidAt) {}

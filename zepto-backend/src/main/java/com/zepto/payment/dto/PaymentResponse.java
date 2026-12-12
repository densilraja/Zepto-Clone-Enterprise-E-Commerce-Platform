package com.zepto.payment.dto;

import com.zepto.payment.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * A payment. Never contains the gateway signature.
 *
 * @param id payment id
 * @param orderId order id
 * @param orderNumber order number, used as Checkout receipt
 * @param razorpayOrderId gateway order id to open Checkout with
 * @param razorpayPaymentId gateway payment id, once paid
 * @param razorpayKeyId public key id for Checkout
 * @param amount amount in rupees
 * @param currency currency code
 * @param status payment status
 * @param method payment method reported by the gateway
 * @param failureReason failure reason, if failed
 * @param paidAt payment time
 */
public record PaymentResponse(
    Long id,
    Long orderId,
    String orderNumber,
    String razorpayOrderId,
    String razorpayPaymentId,
    String razorpayKeyId,
    BigDecimal amount,
    String currency,
    PaymentStatus status,
    String method,
    String failureReason,
    Instant paidAt) {}

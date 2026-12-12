package com.zepto.payment.entity;

/** Lifecycle of a payment attempt. */
public enum PaymentStatus {
  /** Gateway order created; waiting for the customer to pay. */
  CREATED,
  /** Payment captured and verified. */
  SUCCESS,
  /** Payment failed or its signature did not verify. */
  FAILED,
  /** Refund requested from the gateway, not settled yet. */
  REFUND_PENDING,
  /** Refund settled. */
  REFUNDED
}

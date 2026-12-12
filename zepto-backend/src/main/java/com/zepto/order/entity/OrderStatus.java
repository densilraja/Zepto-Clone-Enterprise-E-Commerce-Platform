package com.zepto.order.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * Order lifecycle and its allowed transitions.
 *
 * <pre>
 * PENDING_PAYMENT ─► PAYMENT_SUCCESS ─► CONFIRMED ─► PACKED ─► OUT_FOR_DELIVERY ─► DELIVERED
 *        │                 │                │           │
 *        ├─► PAYMENT_FAILED└───────► CANCELLED ◄────────┘
 *        └─► CANCELLED              │
 *                                   └─► REFUNDED (paid orders, after the refund settles)
 * </pre>
 */
public enum OrderStatus {
  /** Placed; stock reserved; waiting for payment until the payment deadline. */
  PENDING_PAYMENT,
  /** Paid; stock committed; waiting for the store to confirm. */
  PAYMENT_SUCCESS,
  /** Payment failed or the deadline passed; stock released. Terminal. */
  PAYMENT_FAILED,
  /** Accepted by the store. */
  CONFIRMED,
  /** Packed and ready for pickup. */
  PACKED,
  /** With a delivery partner. Can no longer be cancelled. */
  OUT_FOR_DELIVERY,
  /** Delivered. Terminal. */
  DELIVERED,
  /** Cancelled before dispatch. Terminal for unpaid orders; paid orders move to REFUNDED. */
  CANCELLED,
  /** Refund of a cancelled, paid order has settled. Terminal. */
  REFUNDED;

  /**
   * Returns the statuses reachable from this one.
   *
   * @return allowed next statuses
   */
  public Set<OrderStatus> nextStatuses() {
    return switch (this) {
      case PENDING_PAYMENT -> EnumSet.of(PAYMENT_SUCCESS, PAYMENT_FAILED, CANCELLED);
      case PAYMENT_SUCCESS -> EnumSet.of(CONFIRMED, CANCELLED);
      case CONFIRMED -> EnumSet.of(PACKED, CANCELLED);
      case PACKED -> EnumSet.of(OUT_FOR_DELIVERY, CANCELLED);
      case OUT_FOR_DELIVERY -> EnumSet.of(DELIVERED);
      case CANCELLED -> EnumSet.of(REFUNDED);
      case PAYMENT_FAILED, DELIVERED, REFUNDED -> EnumSet.noneOf(OrderStatus.class);
    };
  }

  /**
   * Tells whether a transition is allowed.
   *
   * @param next target status
   * @return {@code true} if reachable in one step
   */
  public boolean canTransitionTo(OrderStatus next) {
    return nextStatuses().contains(next);
  }

  /**
   * Tells whether stock for this order has been committed (sold) rather than only reserved.
   *
   * @return {@code true} once the order is paid
   */
  public boolean isPaid() {
    return this == PAYMENT_SUCCESS || this == CONFIRMED || this == PACKED;
  }
}

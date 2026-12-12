package com.zepto.delivery.entity;

import java.util.EnumSet;
import java.util.Set;

/** Lifecycle of a delivery and its allowed transitions. */
public enum DeliveryStatus {
  /** A partner is assigned and on the way to the store. */
  ASSIGNED,
  /** The partner picked the order up; the order is out for delivery. */
  PICKED_UP,
  /** Handed to the customer. Terminal. */
  DELIVERED,
  /** The order was cancelled before pickup. Terminal. */
  CANCELLED;

  /**
   * Returns the statuses reachable from this one.
   *
   * @return allowed next statuses
   */
  public Set<DeliveryStatus> nextStatuses() {
    return switch (this) {
      case ASSIGNED -> EnumSet.of(PICKED_UP, CANCELLED);
      case PICKED_UP -> EnumSet.of(DELIVERED);
      case DELIVERED, CANCELLED -> EnumSet.noneOf(DeliveryStatus.class);
    };
  }
}

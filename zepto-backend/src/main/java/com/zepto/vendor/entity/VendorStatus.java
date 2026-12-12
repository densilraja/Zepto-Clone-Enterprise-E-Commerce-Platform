package com.zepto.vendor.entity;

import java.util.EnumSet;
import java.util.Set;

/** Onboarding state of a vendor. Only {@link #APPROVED} vendors can log in and sell. */
public enum VendorStatus {
  /** Registered and waiting for an administrator's review. */
  PENDING,
  /** Approved; may log in and manage products. */
  APPROVED,
  /** Rejected with a reason; may not log in. */
  REJECTED,
  /** Approved earlier, suspended by an administrator; may not log in. */
  SUSPENDED;

  /**
   * Returns the statuses reachable from this one.
   *
   * @return allowed next statuses
   */
  public Set<VendorStatus> nextStatuses() {
    return switch (this) {
      case PENDING -> EnumSet.of(APPROVED, REJECTED);
      case APPROVED -> EnumSet.of(SUSPENDED);
      case REJECTED -> EnumSet.of(APPROVED);
      case SUSPENDED -> EnumSet.of(APPROVED);
    };
  }

  /**
   * Tells whether a transition is allowed.
   *
   * @param next target status
   * @return {@code true} if {@code next} is reachable
   */
  public boolean canTransitionTo(VendorStatus next) {
    return nextStatuses().contains(next);
  }
}

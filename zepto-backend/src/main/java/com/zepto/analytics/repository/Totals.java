package com.zepto.analytics.repository;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Raw aggregate row: revenue, order count and units. Aggregates over no rows come back as {@code
 * null}; they are stored as zero.
 *
 * @param revenue revenue, never {@code null}
 * @param orders order count, never {@code null}
 * @param units units sold, never {@code null}
 */
public record Totals(BigDecimal revenue, Long orders, Long units) {

  /** Boxed zero used when an aggregate is {@code null}. */
  private static final Long ZERO_COUNT = 0L;

  /**
   * Replaces {@code null} aggregates with zero.
   *
   * @param revenue revenue or {@code null}
   * @param orders order count or {@code null}
   * @param units units or {@code null}
   */
  public Totals {
    revenue = revenue == null ? BigDecimal.ZERO : revenue;
    orders = Objects.requireNonNullElse(orders, ZERO_COUNT);
    units = Objects.requireNonNullElse(units, ZERO_COUNT);
  }
}

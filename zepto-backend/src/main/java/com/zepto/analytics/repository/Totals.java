package com.zepto.analytics.repository;

import java.math.BigDecimal;

/**
 * Raw aggregate row: revenue, order count and units. Aggregates over no rows come back as {@code
 * null}; they are stored as zero.
 *
 * @param revenue revenue, never {@code null}
 * @param orders order count, never {@code null}
 * @param units units sold, never {@code null}
 */
public record Totals(BigDecimal revenue, Long orders, Long units) {

  /**
   * Replaces {@code null} aggregates with zero.
   *
   * @param revenue revenue or {@code null}
   * @param orders order count or {@code null}
   * @param units units or {@code null}
   */
  public Totals {
    revenue = revenue == null ? BigDecimal.ZERO : revenue;
    orders = orders == null ? 0L : orders;
    units = units == null ? 0L : units;
  }
}

package com.zepto.analytics.dto;

import java.util.List;

/**
 * The admin dashboard header.
 *
 * @param sales sales in the range
 * @param customers registered customers
 * @param pendingVendors vendor applications waiting for review
 * @param lowStockProducts products with low stock
 * @param outOfStockProducts products out of stock
 * @param ordersByStatus orders placed in the range, by current status
 */
public record AdminOverview(
    SalesSummary sales,
    long customers,
    long pendingVendors,
    long lowStockProducts,
    long outOfStockProducts,
    List<StatusCount> ordersByStatus) {

  /**
   * Makes the list immutable.
   *
   * @param sales sales in the range
   * @param customers registered customers
   * @param pendingVendors vendor applications waiting for review
   * @param lowStockProducts products with low stock
   * @param outOfStockProducts products out of stock
   * @param ordersByStatus orders placed in the range, by current status
   */
  public AdminOverview {
    ordersByStatus = List.copyOf(ordersByStatus);
  }
}

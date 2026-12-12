package com.zepto.analytics.dto;

import java.util.List;

/**
 * The vendor dashboard header. Revenue counts only the vendor's own order lines.
 *
 * @param sales the vendor's sales in the range
 * @param lowStockProducts the vendor's products with low stock
 * @param outOfStockProducts the vendor's products out of stock
 * @param ordersByStatus orders with the vendor's products, by current status
 */
public record VendorOverview(
    SalesSummary sales,
    long lowStockProducts,
    long outOfStockProducts,
    List<StatusCount> ordersByStatus) {

  /**
   * Makes the list immutable.
   *
   * @param sales the vendor's sales in the range
   * @param lowStockProducts the vendor's products with low stock
   * @param outOfStockProducts the vendor's products out of stock
   * @param ordersByStatus orders with the vendor's products, by current status
   */
  public VendorOverview {
    ordersByStatus = List.copyOf(ordersByStatus);
  }
}

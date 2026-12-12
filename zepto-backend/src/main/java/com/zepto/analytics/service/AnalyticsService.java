package com.zepto.analytics.service;

import com.zepto.analytics.dto.AdminOverview;
import com.zepto.analytics.dto.DailySales;
import com.zepto.analytics.dto.DateRange;
import com.zepto.analytics.dto.TopProduct;
import com.zepto.analytics.dto.VendorOverview;
import java.util.List;

/** Sales dashboards. Revenue counts orders that are paid and not cancelled or refunded. */
public interface AnalyticsService {

  /**
   * Admin dashboard header.
   *
   * @param range date range
   * @return the overview
   */
  AdminOverview adminOverview(DateRange range);

  /**
   * Vendor dashboard header for the current vendor.
   *
   * @param vendorUserId vendor's account id
   * @param range date range
   * @return the overview
   */
  VendorOverview vendorOverview(Long vendorUserId, DateRange range);

  /**
   * Revenue per day, with zero-filled days.
   *
   * @param vendorUserId vendor's account id, or {@code null} for the whole marketplace
   * @param range date range
   * @return one entry per day of the range
   */
  List<DailySales> dailySales(Long vendorUserId, DateRange range);

  /**
   * Best-selling products.
   *
   * @param vendorUserId vendor's account id, or {@code null} for the whole marketplace
   * @param range date range
   * @param limit number of products, 1 to 50
   * @return products, best first
   */
  List<TopProduct> topProducts(Long vendorUserId, DateRange range, int limit);
}

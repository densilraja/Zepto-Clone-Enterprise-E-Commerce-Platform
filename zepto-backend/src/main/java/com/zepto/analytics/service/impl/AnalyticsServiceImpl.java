package com.zepto.analytics.service.impl;

import com.zepto.analytics.dto.AdminOverview;
import com.zepto.analytics.dto.DailySales;
import com.zepto.analytics.dto.DateRange;
import com.zepto.analytics.dto.SalesSummary;
import com.zepto.analytics.dto.TopProduct;
import com.zepto.analytics.dto.VendorOverview;
import com.zepto.analytics.repository.DailyRow;
import com.zepto.analytics.repository.SalesAnalyticsRepository;
import com.zepto.analytics.repository.Totals;
import com.zepto.analytics.service.AnalyticsService;
import com.zepto.common.money.MoneyUtils;
import com.zepto.inventory.entity.InventoryStatus;
import com.zepto.inventory.repository.InventoryRepository;
import com.zepto.order.entity.OrderStatus;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.repository.VendorRepository;
import com.zepto.vendor.service.VendorService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link AnalyticsService}. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsServiceImpl implements AnalyticsService {

  /** Statuses whose orders count as revenue. */
  static final Set<OrderStatus> REVENUE_STATUSES =
      EnumSet.of(
          OrderStatus.PAYMENT_SUCCESS,
          OrderStatus.CONFIRMED,
          OrderStatus.PACKED,
          OrderStatus.OUT_FOR_DELIVERY,
          OrderStatus.DELIVERED);

  /** Largest number of top products returned. */
  public static final int MAX_TOP_PRODUCTS = 50;

  private final SalesAnalyticsRepository salesRepository;
  private final InventoryRepository inventoryRepository;
  private final UserRepository userRepository;
  private final VendorRepository vendorRepository;
  private final VendorService vendorService;

  /** {@inheritDoc} */
  @Override
  public AdminOverview adminOverview(DateRange range) {
    Totals totals =
        salesRepository.platformTotals(
            REVENUE_STATUSES, range.startInclusive(), range.endExclusive());
    return new AdminOverview(
        summary(totals),
        userRepository.countByRole(UserRole.USER),
        vendorRepository.countByStatusAndDeletedAtIsNull(VendorStatus.PENDING),
        inventoryRepository.countByStatus(null, InventoryStatus.LOW_STOCK),
        inventoryRepository.countByStatus(null, InventoryStatus.OUT_OF_STOCK),
        salesRepository.ordersByStatus(null, range.startInclusive(), range.endExclusive()));
  }

  /** {@inheritDoc} */
  @Override
  public VendorOverview vendorOverview(Long vendorUserId, DateRange range) {
    Long vendorId = vendorService.requireActiveVendor(vendorUserId).getId();
    Totals totals =
        salesRepository.vendorTotals(
            vendorId, REVENUE_STATUSES, range.startInclusive(), range.endExclusive());
    return new VendorOverview(
        summary(totals),
        inventoryRepository.countByStatus(vendorId, InventoryStatus.LOW_STOCK),
        inventoryRepository.countByStatus(vendorId, InventoryStatus.OUT_OF_STOCK),
        salesRepository.ordersByStatus(vendorId, range.startInclusive(), range.endExclusive()));
  }

  /** {@inheritDoc} */
  @Override
  public List<DailySales> dailySales(Long vendorUserId, DateRange range) {
    List<DailyRow> rows =
        vendorUserId == null
            ? salesRepository.platformDaily(
                REVENUE_STATUSES, range.startInclusive(), range.endExclusive())
            : salesRepository.vendorDaily(
                vendorService.requireActiveVendor(vendorUserId).getId(),
                REVENUE_STATUSES,
                range.startInclusive(),
                range.endExclusive());
    return zeroFill(rows, range);
  }

  /** {@inheritDoc} */
  @Override
  public List<TopProduct> topProducts(Long vendorUserId, DateRange range, int limit) {
    int size = Math.clamp(limit, 1, MAX_TOP_PRODUCTS);
    Long vendorId =
        vendorUserId == null ? null : vendorService.requireActiveVendor(vendorUserId).getId();
    return salesRepository.topProducts(
        vendorId,
        REVENUE_STATUSES,
        range.startInclusive(),
        range.endExclusive(),
        PageRequest.of(0, size));
  }

  /**
   * Builds a summary with a rounded average.
   *
   * @param totals raw totals
   * @return the summary
   */
  static SalesSummary summary(Totals totals) {
    BigDecimal revenue = MoneyUtils.normalize(totals.revenue());
    BigDecimal average =
        totals.orders() == 0
            ? MoneyUtils.ZERO
            : revenue.divide(
                BigDecimal.valueOf(totals.orders()), MoneyUtils.SCALE, RoundingMode.HALF_EVEN);
    return new SalesSummary(revenue, totals.orders(), average, totals.units());
  }

  /**
   * Returns one entry per day of the range, with zero for days without sales.
   *
   * @param rows days with sales
   * @param range date range
   * @return the full series
   */
  static List<DailySales> zeroFill(List<DailyRow> rows, DateRange range) {
    Map<LocalDate, DailyRow> byDay =
        rows.stream().collect(Collectors.toMap(DailyRow::date, Function.identity()));
    List<DailySales> series = new ArrayList<>();
    for (LocalDate day = range.from(); !day.isAfter(range.to()); day = day.plusDays(1)) {
      DailyRow row = byDay.get(day);
      series.add(
          row == null
              ? new DailySales(day, MoneyUtils.ZERO, 0)
              : new DailySales(day, MoneyUtils.normalize(row.revenue()), row.orders()));
    }
    return series;
  }
}

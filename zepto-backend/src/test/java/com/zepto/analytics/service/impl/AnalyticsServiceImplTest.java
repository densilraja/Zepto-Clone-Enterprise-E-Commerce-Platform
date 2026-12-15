package com.zepto.analytics.service.impl;

import static com.zepto.support.Entities.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.zepto.analytics.dto.AdminOverview;
import com.zepto.analytics.dto.DailySales;
import com.zepto.analytics.dto.DateRange;
import com.zepto.analytics.dto.SalesSummary;
import com.zepto.analytics.dto.StatusCount;
import com.zepto.analytics.dto.TopProduct;
import com.zepto.analytics.dto.VendorOverview;
import com.zepto.analytics.repository.DailyRow;
import com.zepto.analytics.repository.SalesAnalyticsRepository;
import com.zepto.analytics.repository.Totals;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.money.MoneyUtils;
import com.zepto.inventory.entity.InventoryStatus;
import com.zepto.inventory.repository.InventoryRepository;
import com.zepto.order.entity.OrderStatus;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.repository.VendorRepository;
import com.zepto.vendor.service.VendorService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

/** Unit tests for {@link AnalyticsServiceImpl}. */
@ExtendWith(MockitoExtension.class)
class AnalyticsServiceImplTest {

  private static final DateRange RANGE =
      new DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3));

  @Mock private SalesAnalyticsRepository salesRepository;
  @Mock private InventoryRepository inventoryRepository;
  @Mock private UserRepository userRepository;
  @Mock private VendorRepository vendorRepository;
  @Mock private VendorService vendorService;

  @InjectMocks private AnalyticsServiceImpl service;

  @Test
  @DisplayName("adminOverview aggregates platform totals, counts, and orders by status")
  void adminOverviewSuccess() {
    List<StatusCount> statusCounts = List.of(new StatusCount(OrderStatus.DELIVERED, 3L));
    when(salesRepository.platformTotals(
            AnalyticsServiceImpl.REVENUE_STATUSES, RANGE.startInclusive(), RANGE.endExclusive()))
        .thenReturn(new Totals(new BigDecimal("1000"), 3L, 12L));
    when(userRepository.countByRole(UserRole.USER)).thenReturn(42L);
    when(vendorRepository.countByStatusAndDeletedAtIsNull(VendorStatus.PENDING)).thenReturn(4L);
    when(inventoryRepository.countByStatus(null, InventoryStatus.LOW_STOCK)).thenReturn(7L);
    when(inventoryRepository.countByStatus(null, InventoryStatus.OUT_OF_STOCK)).thenReturn(2L);
    when(salesRepository.ordersByStatus(null, RANGE.startInclusive(), RANGE.endExclusive()))
        .thenReturn(statusCounts);

    AdminOverview overview = service.adminOverview(RANGE);

    assertThat(overview.sales())
        .isEqualTo(new SalesSummary(new BigDecimal("1000.00"), 3L, new BigDecimal("333.33"), 12L));
    assertThat(overview.customers()).isEqualTo(42L);
    assertThat(overview.pendingVendors()).isEqualTo(4L);
    assertThat(overview.lowStockProducts()).isEqualTo(7L);
    assertThat(overview.outOfStockProducts()).isEqualTo(2L);
    assertThat(overview.ordersByStatus()).isEqualTo(statusCounts);
  }

  @Test
  @DisplayName("adminOverview handles zero orders and null aggregate totals cleanly")
  void adminOverviewZeroEmpty() {
    when(salesRepository.platformTotals(
            AnalyticsServiceImpl.REVENUE_STATUSES, RANGE.startInclusive(), RANGE.endExclusive()))
        .thenReturn(new Totals(null, null, null));
    when(userRepository.countByRole(UserRole.USER)).thenReturn(0L);
    when(vendorRepository.countByStatusAndDeletedAtIsNull(VendorStatus.PENDING)).thenReturn(0L);
    when(inventoryRepository.countByStatus(null, InventoryStatus.LOW_STOCK)).thenReturn(0L);
    when(inventoryRepository.countByStatus(null, InventoryStatus.OUT_OF_STOCK)).thenReturn(0L);
    when(salesRepository.ordersByStatus(null, RANGE.startInclusive(), RANGE.endExclusive()))
        .thenReturn(List.of());

    AdminOverview overview = service.adminOverview(RANGE);

    assertThat(overview.sales())
        .isEqualTo(new SalesSummary(MoneyUtils.ZERO, 0L, MoneyUtils.ZERO, 0L));
    assertThat(overview.ordersByStatus()).isEmpty();
  }

  @Test
  @DisplayName("vendorOverview scopes totals, inventory, and status counts to active vendor")
  void vendorOverviewSuccess() {
    Vendor vendor = activeVendor(50L);
    List<StatusCount> statusCounts = List.of(new StatusCount(OrderStatus.CONFIRMED, 2L));
    when(vendorService.requireActiveVendor(10L)).thenReturn(vendor);
    when(salesRepository.vendorTotals(
            50L,
            AnalyticsServiceImpl.REVENUE_STATUSES,
            RANGE.startInclusive(),
            RANGE.endExclusive()))
        .thenReturn(new Totals(new BigDecimal("500.5"), 2L, 5L));
    when(inventoryRepository.countByStatus(50L, InventoryStatus.LOW_STOCK)).thenReturn(3L);
    when(inventoryRepository.countByStatus(50L, InventoryStatus.OUT_OF_STOCK)).thenReturn(1L);
    when(salesRepository.ordersByStatus(50L, RANGE.startInclusive(), RANGE.endExclusive()))
        .thenReturn(statusCounts);

    VendorOverview overview = service.vendorOverview(10L, RANGE);

    assertThat(overview.sales())
        .isEqualTo(new SalesSummary(new BigDecimal("500.50"), 2L, new BigDecimal("250.25"), 5L));
    assertThat(overview.lowStockProducts()).isEqualTo(3L);
    assertThat(overview.outOfStockProducts()).isEqualTo(1L);
    assertThat(overview.ordersByStatus()).isEqualTo(statusCounts);
  }

  @Test
  @DisplayName("vendorOverview propagates failure when vendor is not active")
  void vendorOverviewInactiveVendor() {
    when(vendorService.requireActiveVendor(10L))
        .thenThrow(new BusinessException(ErrorCode.VENDOR_NOT_APPROVED, "Not active"));

    assertThatThrownBy(() -> service.vendorOverview(10L, RANGE))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.VENDOR_NOT_APPROVED);
    verifyNoInteractions(salesRepository, inventoryRepository);
  }

  @Test
  @DisplayName("dailySales zero-fills missing days for platform series")
  void dailySalesPlatformZeroFill() {
    when(salesRepository.platformDaily(
            AnalyticsServiceImpl.REVENUE_STATUSES, RANGE.startInclusive(), RANGE.endExclusive()))
        .thenReturn(List.of(new DailyRow(LocalDate.of(2026, 12, 2), new BigDecimal("250"), 2L)));

    List<DailySales> series = service.dailySales(null, RANGE);

    assertThat(series)
        .containsExactly(
            new DailySales(LocalDate.of(2026, 12, 1), MoneyUtils.ZERO, 0L),
            new DailySales(LocalDate.of(2026, 12, 2), new BigDecimal("250.00"), 2L),
            new DailySales(LocalDate.of(2026, 12, 3), MoneyUtils.ZERO, 0L));
    verifyNoInteractions(vendorService);
  }

  @Test
  @DisplayName("dailySales queries vendor daily rows and returns all zeros when empty")
  void dailySalesVendorEmpty() {
    when(vendorService.requireActiveVendor(10L)).thenReturn(activeVendor(50L));
    when(salesRepository.vendorDaily(
            50L,
            AnalyticsServiceImpl.REVENUE_STATUSES,
            RANGE.startInclusive(),
            RANGE.endExclusive()))
        .thenReturn(List.of());

    List<DailySales> series = service.dailySales(10L, RANGE);

    assertThat(series)
        .containsExactly(
            new DailySales(LocalDate.of(2026, 12, 1), MoneyUtils.ZERO, 0L),
            new DailySales(LocalDate.of(2026, 12, 2), MoneyUtils.ZERO, 0L),
            new DailySales(LocalDate.of(2026, 12, 3), MoneyUtils.ZERO, 0L));
  }

  @Test
  @DisplayName("topProducts clamps limit to [1, MAX_TOP_PRODUCTS] and delegates for platform")
  void topProductsClampsBounds() {
    List<TopProduct> expected = List.of(new TopProduct(1L, "Milk", 10L, new BigDecimal("600.00")));
    when(salesRepository.topProducts(
            null,
            AnalyticsServiceImpl.REVENUE_STATUSES,
            RANGE.startInclusive(),
            RANGE.endExclusive(),
            PageRequest.of(0, 1)))
        .thenReturn(expected);
    when(salesRepository.topProducts(
            null,
            AnalyticsServiceImpl.REVENUE_STATUSES,
            RANGE.startInclusive(),
            RANGE.endExclusive(),
            PageRequest.of(0, AnalyticsServiceImpl.MAX_TOP_PRODUCTS)))
        .thenReturn(expected);

    assertThat(service.topProducts(null, RANGE, 0)).isEqualTo(expected);
    assertThat(service.topProducts(null, RANGE, 500)).isEqualTo(expected);
    verify(salesRepository)
        .topProducts(
            eq(null),
            eq(AnalyticsServiceImpl.REVENUE_STATUSES),
            eq(RANGE.startInclusive()),
            eq(RANGE.endExclusive()),
            eq(PageRequest.of(0, 1)));
    verify(salesRepository)
        .topProducts(
            eq(null),
            eq(AnalyticsServiceImpl.REVENUE_STATUSES),
            eq(RANGE.startInclusive()),
            eq(RANGE.endExclusive()),
            eq(PageRequest.of(0, AnalyticsServiceImpl.MAX_TOP_PRODUCTS)));
  }

  @Test
  @DisplayName("topProducts scopes query to active vendor when vendorUserId is given")
  void topProductsVendorScoped() {
    when(vendorService.requireActiveVendor(10L)).thenReturn(activeVendor(50L));
    List<TopProduct> expected = List.of(new TopProduct(2L, "Bread", 4L, new BigDecimal("200.00")));
    when(salesRepository.topProducts(
            50L,
            AnalyticsServiceImpl.REVENUE_STATUSES,
            RANGE.startInclusive(),
            RANGE.endExclusive(),
            PageRequest.of(0, 10)))
        .thenReturn(expected);

    assertThat(service.topProducts(10L, RANGE, 10)).isEqualTo(expected);
  }

  @Test
  @DisplayName("DateRange rejects reversed bounds and ranges exceeding MAX_DAYS")
  void dateRangeValidation() {
    LocalDate start = LocalDate.of(2026, 12, 10);
    LocalDate beforeStart = LocalDate.of(2026, 12, 9);
    LocalDate tooFar = start.plusDays(DateRange.MAX_DAYS);

    assertThatThrownBy(() -> new DateRange(start, beforeStart))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.VALIDATION_FAILED);

    assertThatThrownBy(() -> new DateRange(start, tooFar))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.VALIDATION_FAILED);
  }

  private static Vendor activeVendor(long id) {
    User owner =
        withId(
            User.builder()
                .firstName("V")
                .lastName("Owner")
                .email("vendor@shop.in")
                .phone("9876543210")
                .passwordHash("hash")
                .role(UserRole.VENDOR)
                .build(),
            10L);
    return withId(
        Vendor.builder()
            .shopName("Shop")
            .gstNumber("27ABCDE1234F1Z5")
            .businessType(BusinessType.GROCERY)
            .user(owner)
            .build(),
        id);
  }
}

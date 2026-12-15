package com.zepto.analytics.controller;

import com.zepto.analytics.dto.AdminOverview;
import com.zepto.analytics.dto.DailySales;
import com.zepto.analytics.dto.DateRange;
import com.zepto.analytics.dto.TopProduct;
import com.zepto.analytics.service.AnalyticsService;
import com.zepto.common.web.ApiResponse;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Marketplace dashboards. ADMIN only. Dates are UTC days, both ends inclusive. */
@Validated
@RestController
@RequestMapping("/api/v1/admin/analytics")
@RequiredArgsConstructor
@PreAuthorize(Roles.ADMIN)
@Tag(name = "Admin: analytics", description = "Marketplace sales dashboards. ADMIN only.")
public class AdminAnalyticsController {

  private final AnalyticsService analyticsService;
  private final Clock clock;

  /**
   * Returns the dashboard header.
   *
   * @param from first day, default 29 days before {@code to}
   * @param to last day, default today
   * @return the overview
   */
  @GetMapping("/overview")
  @Operation(summary = "Revenue, orders, customers, pending vendors and stock alerts")
  public ResponseEntity<ApiResponse<AdminOverview>> overview(
      @Parameter(description = "First day (UTC), yyyy-MM-dd")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate from,
      @Parameter(description = "Last day (UTC), yyyy-MM-dd")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate to) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Admin analytics overview retrieved",
            analyticsService.adminOverview(DateRange.of(from, to, clock))));
  }

  /**
   * Returns revenue per day.
   *
   * @param from first day
   * @param to last day
   * @return one entry per day
   */
  @GetMapping("/sales")
  @Operation(summary = "Revenue per day")
  public ResponseEntity<ApiResponse<List<DailySales>>> sales(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Daily sales retrieved",
            analyticsService.dailySales(null, DateRange.of(from, to, clock))));
  }

  /**
   * Returns best-selling products.
   *
   * @param from first day
   * @param to last day
   * @param limit number of products
   * @return products, best first
   */
  @GetMapping("/top-products")
  @Operation(summary = "Best-selling products by units")
  public ResponseEntity<ApiResponse<List<TopProduct>>> topProducts(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Top products retrieved",
            analyticsService.topProducts(null, DateRange.of(from, to, clock), limit)));
  }
}

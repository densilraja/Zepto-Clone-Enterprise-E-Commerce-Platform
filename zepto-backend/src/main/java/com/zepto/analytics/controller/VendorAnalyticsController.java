package com.zepto.analytics.controller;

import com.zepto.analytics.dto.DailySales;
import com.zepto.analytics.dto.DateRange;
import com.zepto.analytics.dto.TopProduct;
import com.zepto.analytics.dto.VendorOverview;
import com.zepto.analytics.service.AnalyticsService;
import com.zepto.common.web.ApiResponse;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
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

/** The current vendor's dashboards. VENDOR only. Dates are UTC days, both ends inclusive. */
@Validated
@RestController
@RequestMapping("/api/v1/vendors/me/analytics")
@RequiredArgsConstructor
@PreAuthorize(Roles.VENDOR)
@Tag(name = "Vendor: analytics", description = "My sales dashboards. VENDOR only.")
public class VendorAnalyticsController {

  private final AnalyticsService analyticsService;
  private final Clock clock;

  /**
   * Returns my dashboard header.
   *
   * @param user current vendor
   * @param from first day
   * @param to last day
   * @return the overview
   */
  @GetMapping("/overview")
  @Operation(summary = "My revenue, orders and stock alerts")
  public ResponseEntity<ApiResponse<VendorOverview>> overview(
      @CurrentUser AuthenticatedUser user,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Vendor analytics overview retrieved",
            analyticsService.vendorOverview(user.id(), DateRange.of(from, to, clock))));
  }

  /**
   * Returns my revenue per day.
   *
   * @param user current vendor
   * @param from first day
   * @param to last day
   * @return one entry per day
   */
  @GetMapping("/sales")
  @Operation(summary = "My revenue per day")
  public ResponseEntity<ApiResponse<List<DailySales>>> sales(
      @CurrentUser AuthenticatedUser user,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Vendor daily sales retrieved",
            analyticsService.dailySales(user.id(), DateRange.of(from, to, clock))));
  }

  /**
   * Returns my best-selling products.
   *
   * @param user current vendor
   * @param from first day
   * @param to last day
   * @param limit number of products
   * @return products, best first
   */
  @GetMapping("/top-products")
  @Operation(summary = "My best-selling products")
  public ResponseEntity<ApiResponse<List<TopProduct>>> topProducts(
      @CurrentUser AuthenticatedUser user,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Vendor top products retrieved",
            analyticsService.topProducts(user.id(), DateRange.of(from, to, clock), limit)));
  }
}

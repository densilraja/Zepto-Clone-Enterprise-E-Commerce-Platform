package com.zepto.coupon.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.common.web.PageResponse;
import com.zepto.coupon.dto.CouponRequest;
import com.zepto.coupon.dto.CouponResponse;
import com.zepto.coupon.service.CouponService;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Coupon management. ADMIN only. */
@RestController
@RequestMapping("/api/v1/admin/coupons")
@RequiredArgsConstructor
@PreAuthorize(Roles.ADMIN)
@Tag(name = "Admin: coupons", description = "Create, update and deactivate coupons. ADMIN only.")
public class AdminCouponController {

  private final CouponService couponService;

  /**
   * Lists coupons.
   *
   * @param pageable page, size (max 100) and sort
   * @return one page of coupons
   */
  @GetMapping
  @Operation(summary = "List coupons")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of coupons")
  public ResponseEntity<ApiResponse<PageResponse<CouponResponse>>> list(
      @ParameterObject @PageableDefault(sort = "expiresAt", direction = Sort.Direction.DESC)
          Pageable pageable) {
    return ResponseEntity.ok(ApiResponse.ok("Coupons retrieved", couponService.list(pageable)));
  }

  /**
   * Returns a coupon.
   *
   * @param couponId coupon id
   * @return the coupon
   */
  @GetMapping("/{couponId}")
  @Operation(summary = "Get a coupon")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Coupon")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<CouponResponse>> get(@PathVariable Long couponId) {
    return ResponseEntity.ok(ApiResponse.ok("Coupon retrieved", couponService.get(couponId)));
  }

  /**
   * Creates a coupon.
   *
   * @param request coupon data
   * @return 201 with {@code Location}
   */
  @PostMapping
  @Operation(summary = "Create a coupon")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Created")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "RESOURCE_ALREADY_EXISTS")
  public ResponseEntity<ApiResponse<CouponResponse>> create(
      @Valid @RequestBody CouponRequest request) {
    CouponResponse created = couponService.create(request);
    return ResponseEntity.created(URI.create("/api/v1/admin/coupons/" + created.id()))
        .body(ApiResponse.ok("Coupon created", created));
  }

  /**
   * Updates a coupon.
   *
   * @param couponId coupon id
   * @param request new data
   * @return the coupon
   */
  @PutMapping("/{couponId}")
  @Operation(summary = "Update a coupon")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Updated")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "RESOURCE_ALREADY_EXISTS")
  public ResponseEntity<ApiResponse<CouponResponse>> update(
      @PathVariable Long couponId, @Valid @RequestBody CouponRequest request) {
    return ResponseEntity.ok(
        ApiResponse.ok("Coupon updated", couponService.update(couponId, request)));
  }

  /**
   * Deactivates a coupon.
   *
   * @param couponId coupon id
   * @return 200 confirmation
   */
  @DeleteMapping("/{couponId}")
  @Operation(summary = "Deactivate a coupon")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Deactivated")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<Void>> deactivate(@PathVariable Long couponId) {
    couponService.deactivate(couponId);
    return ResponseEntity.ok(ApiResponse.ok("Coupon deactivated"));
  }
}

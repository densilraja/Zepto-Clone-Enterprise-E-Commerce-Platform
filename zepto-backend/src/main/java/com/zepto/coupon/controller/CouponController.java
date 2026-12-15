package com.zepto.coupon.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.coupon.dto.CouponResponse;
import com.zepto.coupon.service.CouponService;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Coupons a customer can use now. USER only. */
@RestController
@RequestMapping("/api/v1/coupons")
@RequiredArgsConstructor
@PreAuthorize(Roles.USER)
@Tag(name = "Coupons", description = "Available coupons. USER only.")
public class CouponController {

  private final CouponService couponService;

  /**
   * Lists coupons that can be used now.
   *
   * @return available coupons
   */
  @GetMapping
  @Operation(summary = "List available coupons")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Coupons")
  public ResponseEntity<ApiResponse<List<CouponResponse>>> listAvailable() {
    return ResponseEntity.ok(
        ApiResponse.ok("Available coupons retrieved", couponService.listAvailable()));
  }
}

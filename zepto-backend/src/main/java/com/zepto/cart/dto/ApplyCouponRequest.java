package com.zepto.cart.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Applies a coupon to the cart.
 *
 * @param code coupon code, any case
 */
public record ApplyCouponRequest(
    @Schema(example = "WELCOME50") @NotBlank @Size(max = 30) String code) {}

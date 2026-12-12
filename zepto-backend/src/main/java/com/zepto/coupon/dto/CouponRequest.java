package com.zepto.coupon.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.zepto.common.validation.ValidationPatterns;
import com.zepto.coupon.entity.DiscountType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Create or update a coupon.
 *
 * @param code upper-case code
 * @param description optional description
 * @param discountType percentage or fixed
 * @param discountValue percentage (at most 100) or rupee amount
 * @param minimumOrderAmount minimum subtotal
 * @param maximumDiscount optional cap
 * @param expiresAt expiry, in the future
 * @param perUserLimit redemptions per user, default 1
 * @param totalUsageLimit optional total redemptions
 * @param active whether it can be used; default {@code true}
 */
public record CouponRequest(
    @Schema(example = "WELCOME50")
        @NotNull
        @Pattern(
            regexp = ValidationPatterns.COUPON_CODE,
            message = ValidationPatterns.COUPON_CODE_MESSAGE)
        String code,
    @Size(max = 500) String description,
    @NotNull DiscountType discountType,
    @Schema(example = "10.00")
        @NotNull
        @DecimalMin(value = "0.01")
        @Digits(integer = 8, fraction = 2)
        BigDecimal discountValue,
    @Schema(example = "199.00") @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2)
        BigDecimal minimumOrderAmount,
    @Schema(example = "100.00") @DecimalMin(value = "0.01") @Digits(integer = 8, fraction = 2)
        BigDecimal maximumDiscount,
    @NotNull @Future Instant expiresAt,
    @Positive @Max(1000) Integer perUserLimit,
    @Positive Integer totalUsageLimit,
    Boolean active) {

  /**
   * A percentage discount cannot exceed 100.
   *
   * @return {@code true} when valid
   */
  @JsonIgnore
  @AssertTrue(message = "percentage discountValue must be at most 100")
  public boolean isPercentageValid() {
    return discountType != DiscountType.PERCENTAGE
        || discountValue == null
        || discountValue.compareTo(BigDecimal.valueOf(100)) <= 0;
  }
}

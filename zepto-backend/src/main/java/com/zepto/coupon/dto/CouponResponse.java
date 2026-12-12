package com.zepto.coupon.dto;

import com.zepto.coupon.entity.DiscountType;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * A coupon.
 *
 * @param id coupon id
 * @param code code
 * @param description description
 * @param discountType discount type
 * @param discountValue percentage or rupee amount
 * @param minimumOrderAmount minimum subtotal
 * @param maximumDiscount cap, may be {@code null}
 * @param expiresAt expiry
 * @param active whether it can be used
 * @param perUserLimit redemptions per user
 * @param totalUsageLimit total redemptions, may be {@code null}
 * @param timesUsed redemptions so far
 */
public record CouponResponse(
    Long id,
    String code,
    String description,
    DiscountType discountType,
    BigDecimal discountValue,
    BigDecimal minimumOrderAmount,
    BigDecimal maximumDiscount,
    Instant expiresAt,
    boolean active,
    int perUserLimit,
    Integer totalUsageLimit,
    int timesUsed) {}

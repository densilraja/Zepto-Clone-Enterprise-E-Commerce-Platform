package com.zepto.coupon.dto;

import java.math.BigDecimal;

/**
 * Result of applying a coupon to a subtotal.
 *
 * @param code coupon code
 * @param discount discount in rupees
 */
public record AppliedCoupon(String code, BigDecimal discount) {}

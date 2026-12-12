package com.zepto.coupon.entity;

/** How a coupon's {@code discountValue} is interpreted. */
public enum DiscountType {
  /** {@code discountValue} percent of the subtotal, capped at {@code maximumDiscount}. */
  PERCENTAGE,
  /** {@code discountValue} rupees off the subtotal. */
  FIXED
}

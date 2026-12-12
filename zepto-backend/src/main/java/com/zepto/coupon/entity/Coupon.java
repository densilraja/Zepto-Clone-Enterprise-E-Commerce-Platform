package com.zepto.coupon.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.common.money.MoneyUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A discount coupon (table {@code coupons}).
 *
 * <p>Codes are stored in upper case and are unique. {@code timesUsed} counts redemptions across all
 * users and is compared with the optional {@code totalUsageLimit}; per-user usage is counted from
 * {@link CouponRedemption} rows.
 */
@Getter
@Setter
@Entity
@Table(name = "coupons")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Coupon extends BaseEntity {

  @Column(name = "code", nullable = false, unique = true, length = 30)
  private String code;

  @Column(name = "description", length = 500)
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(name = "discount_type", nullable = false, length = 20)
  private DiscountType discountType;

  /** Percentage (0-100) or rupee amount, depending on {@link #discountType}. */
  @Column(name = "discount_value", nullable = false, precision = 10, scale = 2)
  private BigDecimal discountValue;

  /** Smallest subtotal the coupon applies to. */
  @Column(name = "minimum_order_amount", nullable = false, precision = 10, scale = 2)
  private BigDecimal minimumOrderAmount;

  /** Cap on the discount for percentage coupons; {@code null} means no cap. */
  @Column(name = "maximum_discount", precision = 10, scale = 2)
  private BigDecimal maximumDiscount;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "active", nullable = false)
  private boolean active;

  /** How many times one user may redeem the coupon. */
  @Column(name = "per_user_limit", nullable = false)
  private int perUserLimit;

  /** How many times the coupon may be redeemed in total; {@code null} means unlimited. */
  @Column(name = "total_usage_limit")
  private Integer totalUsageLimit;

  @Column(name = "times_used", nullable = false)
  private int timesUsed;

  /**
   * Creates an active coupon.
   *
   * @param code unique upper-case code
   * @param description optional description
   * @param discountType discount type
   * @param discountValue percentage or rupee amount
   * @param minimumOrderAmount minimum subtotal
   * @param maximumDiscount optional cap
   * @param expiresAt expiry instant
   * @param perUserLimit redemptions per user
   * @param totalUsageLimit optional total redemptions
   */
  @Builder
  @SuppressWarnings("checkstyle:ParameterNumber")
  public Coupon(
      String code,
      String description,
      DiscountType discountType,
      BigDecimal discountValue,
      BigDecimal minimumOrderAmount,
      BigDecimal maximumDiscount,
      Instant expiresAt,
      int perUserLimit,
      Integer totalUsageLimit) {
    this.code = code;
    this.description = description;
    this.discountType = discountType;
    this.discountValue = discountValue;
    this.minimumOrderAmount = minimumOrderAmount;
    this.maximumDiscount = maximumDiscount;
    this.expiresAt = expiresAt;
    this.perUserLimit = perUserLimit;
    this.totalUsageLimit = totalUsageLimit;
    this.active = true;
  }

  /**
   * Computes the discount for a subtotal, ignoring eligibility rules.
   *
   * @param subtotal cart subtotal
   * @return the discount, rounded to the paisa and never more than the subtotal
   */
  public BigDecimal discountFor(BigDecimal subtotal) {
    BigDecimal discount =
        discountType == DiscountType.PERCENTAGE
            ? MoneyUtils.percentOf(subtotal, discountValue)
            : MoneyUtils.normalize(discountValue);
    if (maximumDiscount != null && discount.compareTo(maximumDiscount) > 0) {
      discount = MoneyUtils.normalize(maximumDiscount);
    }
    return discount.min(MoneyUtils.normalize(subtotal));
  }

  /**
   * Tells whether the total usage limit is reached.
   *
   * @return {@code true} if no more redemptions are allowed
   */
  public boolean isExhausted() {
    return totalUsageLimit != null && timesUsed >= totalUsageLimit;
  }

  /** Counts one redemption. */
  public void incrementUsage() {
    timesUsed++;
  }

  /** Reverts one redemption, for example when the order is cancelled. */
  public void decrementUsage() {
    if (timesUsed > 0) {
      timesUsed--;
    }
  }
}

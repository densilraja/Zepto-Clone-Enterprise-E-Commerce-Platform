package com.zepto.coupon.entity;

import com.zepto.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * One use of a coupon on an order (table {@code coupon_redemptions}); each order has at most one.
 * Deleted again when the order is cancelled or its payment fails.
 */
@Getter
@Entity
@Table(name = "coupon_redemptions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CouponRedemption extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "coupon_id", nullable = false)
  private Coupon coupon;

  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Column(name = "order_id", nullable = false, unique = true)
  private Long orderId;

  @Column(name = "discount_amount", nullable = false, precision = 10, scale = 2)
  private BigDecimal discountAmount;

  /**
   * Creates a redemption.
   *
   * @param coupon coupon used
   * @param userId customer
   * @param orderId order
   * @param discountAmount discount granted
   */
  public CouponRedemption(Coupon coupon, Long userId, Long orderId, BigDecimal discountAmount) {
    this.coupon = coupon;
    this.userId = userId;
    this.orderId = orderId;
    this.discountAmount = discountAmount;
  }
}

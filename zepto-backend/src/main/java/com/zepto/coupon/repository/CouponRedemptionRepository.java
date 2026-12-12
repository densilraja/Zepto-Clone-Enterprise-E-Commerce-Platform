package com.zepto.coupon.repository;

import com.zepto.coupon.entity.CouponRedemption;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for {@link CouponRedemption}. */
public interface CouponRedemptionRepository extends JpaRepository<CouponRedemption, Long> {

  /**
   * Counts how often a user redeemed a coupon.
   *
   * @param couponId coupon id
   * @param userId customer id
   * @return number of redemptions
   */
  long countByCouponIdAndUserId(Long couponId, Long userId);

  /**
   * Finds the redemption of an order.
   *
   * @param orderId order id
   * @return the redemption, if the order used a coupon
   */
  Optional<CouponRedemption> findByOrderId(Long orderId);
}

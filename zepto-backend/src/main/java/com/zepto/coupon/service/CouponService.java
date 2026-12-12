package com.zepto.coupon.service;

import com.zepto.common.web.PageResponse;
import com.zepto.coupon.dto.AppliedCoupon;
import com.zepto.coupon.dto.CouponRequest;
import com.zepto.coupon.dto.CouponResponse;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Pageable;

/**
 * Coupon administration and the single place where coupon eligibility is decided: active flag,
 * expiry, minimum order amount, maximum discount, per-user and total usage limits.
 */
public interface CouponService {

  /**
   * Creates a coupon.
   *
   * @param request coupon data
   * @return the coupon
   * @throws com.zepto.common.exception.ResourceAlreadyExistsException if the code is taken
   */
  CouponResponse create(CouponRequest request);

  /**
   * Updates a coupon.
   *
   * @param couponId coupon id
   * @param request new data
   * @return the coupon
   */
  CouponResponse update(Long couponId, CouponRequest request);

  /**
   * Returns a coupon.
   *
   * @param couponId coupon id
   * @return the coupon
   */
  CouponResponse get(Long couponId);

  /**
   * Lists all coupons.
   *
   * @param pageable page request
   * @return one page of coupons
   */
  PageResponse<CouponResponse> list(Pageable pageable);

  /**
   * Deactivates a coupon; it stays in the database for order history.
   *
   * @param couponId coupon id
   */
  void deactivate(Long couponId);

  /**
   * Lists coupons a shopper can use now.
   *
   * @return active, unexpired coupons that are not used up
   */
  List<CouponResponse> listAvailable();

  /**
   * Checks eligibility and computes the discount without recording a redemption.
   *
   * @param code coupon code, any case
   * @param userId customer
   * @param subtotal cart subtotal
   * @return the applied coupon
   * @throws com.zepto.common.exception.CouponNotApplicableException if not eligible
   */
  AppliedCoupon evaluate(String code, Long userId, BigDecimal subtotal);

  /**
   * Checks eligibility under a row lock and records a redemption for an order.
   *
   * @param code coupon code
   * @param userId customer
   * @param orderId order
   * @param subtotal order subtotal
   * @return the applied coupon
   * @throws com.zepto.common.exception.CouponNotApplicableException if not eligible
   */
  AppliedCoupon redeem(String code, Long userId, Long orderId, BigDecimal subtotal);

  /**
   * Reverts the redemption of an order, if any.
   *
   * @param orderId order
   */
  void releaseRedemption(Long orderId);
}

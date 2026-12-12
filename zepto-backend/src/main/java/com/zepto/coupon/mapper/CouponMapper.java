package com.zepto.coupon.mapper;

import com.zepto.coupon.dto.CouponResponse;
import com.zepto.coupon.entity.Coupon;
import org.mapstruct.Mapper;

/** Maps {@link Coupon} entities to API responses. */
@Mapper
public interface CouponMapper {

  /**
   * Converts a coupon.
   *
   * @param coupon the coupon
   * @return the response
   */
  CouponResponse toResponse(Coupon coupon);
}

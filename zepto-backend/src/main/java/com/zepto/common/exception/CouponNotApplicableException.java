package com.zepto.common.exception;

/**
 * Thrown when a coupon is unknown, inactive, expired, used up or below its minimum order amount.
 */
public class CouponNotApplicableException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   */
  public CouponNotApplicableException(String message) {
    super(ErrorCode.COUPON_NOT_APPLICABLE, message);
  }
}

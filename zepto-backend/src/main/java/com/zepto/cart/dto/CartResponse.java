package com.zepto.cart.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * The cart with totals.
 *
 * @param items lines
 * @param totalItems sum of quantities
 * @param subtotal sum of line totals
 * @param couponCode applied coupon, or {@code null}
 * @param couponMessage why the coupon currently gives no discount, or {@code null}
 * @param discount coupon discount
 * @param total amount payable
 */
public record CartResponse(
    List<CartItemResponse> items,
    int totalItems,
    BigDecimal subtotal,
    String couponCode,
    String couponMessage,
    BigDecimal discount,
    BigDecimal total) {

  /**
   * Makes the item list immutable.
   *
   * @param items lines
   * @param totalItems sum of quantities
   * @param subtotal sum of line totals
   * @param couponCode applied coupon, or {@code null}
   * @param couponMessage why the coupon currently gives no discount, or {@code null}
   * @param discount coupon discount
   * @param total amount payable
   */
  public CartResponse {
    items = List.copyOf(items);
  }
}

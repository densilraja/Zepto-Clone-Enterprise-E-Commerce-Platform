package com.zepto.cart.service;

import com.zepto.cart.dto.CartItemRequest;
import com.zepto.cart.dto.CartResponse;
import com.zepto.cart.entity.Cart;

/**
 * The current customer's cart. Every method takes the user id from the security context, so a user
 * can only ever see or change their own cart.
 */
public interface CartService {

  /**
   * Returns the cart with current prices and totals; an empty cart if none exists.
   *
   * @param userId current user
   * @return the cart
   */
  CartResponse getCart(Long userId);

  /**
   * Adds units of a product, creating the cart and the line when needed.
   *
   * @param userId current user
   * @param request product and quantity
   * @return the updated cart
   * @throws com.zepto.common.exception.BusinessException with {@code PRODUCT_UNAVAILABLE} if the
   *     product is inactive or deleted
   * @throws com.zepto.common.exception.InsufficientStockException if the new quantity exceeds
   *     available stock
   */
  CartResponse addItem(Long userId, CartItemRequest request);

  /**
   * Sets the quantity of a line.
   *
   * @param userId current user
   * @param productId product id
   * @param quantity new quantity
   * @return the updated cart
   */
  CartResponse updateQuantity(Long userId, Long productId, int quantity);

  /**
   * Removes a line.
   *
   * @param userId current user
   * @param productId product id
   * @return the updated cart
   */
  CartResponse removeItem(Long userId, Long productId);

  /**
   * Removes all lines and the coupon.
   *
   * @param userId current user
   */
  void clear(Long userId);

  /**
   * Validates and applies a coupon to the cart.
   *
   * @param userId current user
   * @param code coupon code
   * @return the updated cart
   * @throws com.zepto.common.exception.CouponNotApplicableException if not eligible
   */
  CartResponse applyCoupon(Long userId, String code);

  /**
   * Removes the coupon.
   *
   * @param userId current user
   * @return the updated cart
   */
  CartResponse removeCoupon(Long userId);

  /**
   * Loads the cart entity for checkout.
   *
   * @param userId current user
   * @return the cart
   * @throws com.zepto.common.exception.BusinessException with {@code CART_EMPTY} if there is no
   *     cart or it has no items
   */
  Cart requireNonEmptyCart(Long userId);
}

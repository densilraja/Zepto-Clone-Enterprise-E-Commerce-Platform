package com.zepto.cart.controller;

import com.zepto.cart.dto.ApplyCouponRequest;
import com.zepto.cart.dto.CartItemRequest;
import com.zepto.cart.dto.CartQuantityRequest;
import com.zepto.cart.dto.CartResponse;
import com.zepto.cart.service.CartService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The current customer's cart. USER only. */
@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
@PreAuthorize(Roles.USER)
@Tag(name = "Cart", description = "My shopping cart. USER only.")
public class CartController {

  private final CartService cartService;

  /**
   * Returns my cart.
   *
   * @param user current user
   * @return the cart with totals
   */
  @GetMapping
  @Operation(summary = "Get my cart")
  @ApiResponse(responseCode = "200", description = "Cart")
  public CartResponse get(@CurrentUser AuthenticatedUser user) {
    return cartService.getCart(user.id());
  }

  /**
   * Adds a product to my cart.
   *
   * @param user current user
   * @param request product and quantity
   * @return the updated cart
   */
  @PostMapping("/items")
  @Operation(summary = "Add a product to my cart")
  @ApiResponse(responseCode = "200", description = "Updated cart")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND (product)")
  @ApiResponse(responseCode = "422", description = "INSUFFICIENT_STOCK or PRODUCT_UNAVAILABLE")
  public CartResponse addItem(
      @CurrentUser AuthenticatedUser user, @Valid @RequestBody CartItemRequest request) {
    return cartService.addItem(user.id(), request);
  }

  /**
   * Sets the quantity of a line.
   *
   * @param user current user
   * @param productId product id
   * @param request new quantity
   * @return the updated cart
   */
  @PutMapping("/items/{productId}")
  @Operation(summary = "Change the quantity of a product in my cart")
  @ApiResponse(responseCode = "200", description = "Updated cart")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
  @ApiResponse(responseCode = "422", description = "INSUFFICIENT_STOCK")
  public CartResponse updateQuantity(
      @CurrentUser AuthenticatedUser user,
      @PathVariable Long productId,
      @Valid @RequestBody CartQuantityRequest request) {
    return cartService.updateQuantity(user.id(), productId, request.quantity());
  }

  /**
   * Removes a line.
   *
   * @param user current user
   * @param productId product id
   * @return the updated cart
   */
  @DeleteMapping("/items/{productId}")
  @Operation(summary = "Remove a product from my cart")
  @ApiResponse(responseCode = "200", description = "Updated cart")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
  public CartResponse removeItem(
      @CurrentUser AuthenticatedUser user, @PathVariable Long productId) {
    return cartService.removeItem(user.id(), productId);
  }

  /**
   * Empties my cart.
   *
   * @param user current user
   * @return 204
   */
  @DeleteMapping
  @Operation(summary = "Empty my cart")
  @ApiResponse(responseCode = "204", description = "Emptied")
  public ResponseEntity<Void> clear(@CurrentUser AuthenticatedUser user) {
    cartService.clear(user.id());
    return ResponseEntity.noContent().build();
  }

  /**
   * Applies a coupon.
   *
   * @param user current user
   * @param request coupon code
   * @return the updated cart
   */
  @PostMapping("/coupon")
  @Operation(summary = "Apply a coupon to my cart")
  @ApiResponse(responseCode = "200", description = "Updated cart")
  @ApiResponse(responseCode = "422", description = "COUPON_NOT_APPLICABLE or CART_EMPTY")
  public CartResponse applyCoupon(
      @CurrentUser AuthenticatedUser user, @Valid @RequestBody ApplyCouponRequest request) {
    return cartService.applyCoupon(user.id(), request.code());
  }

  /**
   * Removes the coupon.
   *
   * @param user current user
   * @return the updated cart
   */
  @DeleteMapping("/coupon")
  @Operation(summary = "Remove the coupon from my cart")
  @ApiResponse(responseCode = "200", description = "Updated cart")
  public CartResponse removeCoupon(@CurrentUser AuthenticatedUser user) {
    return cartService.removeCoupon(user.id());
  }
}

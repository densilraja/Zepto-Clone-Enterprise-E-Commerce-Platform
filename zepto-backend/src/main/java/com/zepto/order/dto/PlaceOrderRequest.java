package com.zepto.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Places an order from the current cart. The customer is taken from the access token, never from
 * the body.
 *
 * @param addressId id of one of the customer's saved addresses
 * @param couponCode optional coupon; defaults to the coupon applied to the cart
 */
public record PlaceOrderRequest(
    @Schema(example = "12") @NotNull @Positive Long addressId,
    @Schema(example = "WELCOME50") @Size(max = 30) String couponCode) {}

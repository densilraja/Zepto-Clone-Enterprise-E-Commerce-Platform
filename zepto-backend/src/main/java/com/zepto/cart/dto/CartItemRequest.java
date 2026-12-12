package com.zepto.cart.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Adds units of a product to the cart.
 *
 * @param productId product id
 * @param quantity units to add, 1-50
 */
public record CartItemRequest(
    @NotNull @Positive Long productId,
    @Schema(example = "2") @NotNull @Positive @Max(50) Integer quantity) {}

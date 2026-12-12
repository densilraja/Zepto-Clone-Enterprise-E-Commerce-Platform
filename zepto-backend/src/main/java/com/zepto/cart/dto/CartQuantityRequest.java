package com.zepto.cart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Sets the quantity of a cart line.
 *
 * @param quantity new quantity, 1-50
 */
public record CartQuantityRequest(@NotNull @Positive @Max(50) Integer quantity) {}

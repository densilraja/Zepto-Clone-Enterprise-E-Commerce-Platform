package com.zepto.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Starts payment of one of the customer's orders. The amount is always taken from the order.
 *
 * @param orderId order id
 */
public record CreatePaymentRequest(@NotNull @Positive Long orderId) {}

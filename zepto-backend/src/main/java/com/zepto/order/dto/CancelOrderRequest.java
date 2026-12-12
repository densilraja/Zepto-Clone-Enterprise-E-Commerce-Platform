package com.zepto.order.dto;

import jakarta.validation.constraints.Size;

/**
 * Optional reason for a cancellation.
 *
 * @param reason free text shown on the order
 */
public record CancelOrderRequest(@Size(max = 255) String reason) {}

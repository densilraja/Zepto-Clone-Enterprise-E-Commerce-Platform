package com.zepto.delivery.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Assigns a packed order to an available partner.
 *
 * @param orderId order id
 * @param partnerId partner id
 */
public record AssignDeliveryRequest(
    @NotNull @Positive Long orderId, @NotNull @Positive Long partnerId) {}

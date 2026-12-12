package com.zepto.delivery.dto;

import com.zepto.delivery.entity.DeliveryStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Partner update of a delivery.
 *
 * @param status {@code PICKED_UP} or {@code DELIVERED}
 * @param note optional note shown to the customer
 */
public record UpdateDeliveryStatusRequest(
    @NotNull DeliveryStatus status, @Size(max = 255) String note) {}

package com.zepto.order.dto;

import com.zepto.order.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Moves an order to a new status (staff only). Must be a legal transition.
 *
 * @param status target status
 */
public record UpdateOrderStatusRequest(@NotNull OrderStatus status) {}

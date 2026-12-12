package com.zepto.order.dto;

import com.zepto.order.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * An order in a list, without lines.
 *
 * @param id order id
 * @param orderNumber public order number
 * @param status status
 * @param totalAmount amount payable
 * @param placedAt placement time
 */
public record OrderSummaryResponse(
    Long id, String orderNumber, OrderStatus status, BigDecimal totalAmount, Instant placedAt) {}

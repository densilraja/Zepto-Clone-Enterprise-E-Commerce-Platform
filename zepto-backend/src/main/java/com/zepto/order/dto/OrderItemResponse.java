package com.zepto.order.dto;

import java.math.BigDecimal;

/**
 * One order line.
 *
 * @param productId product id
 * @param productName name at purchase time
 * @param quantity units
 * @param price unit price paid
 * @param totalPrice line total
 */
public record OrderItemResponse(
    Long productId, String productName, int quantity, BigDecimal price, BigDecimal totalPrice) {}

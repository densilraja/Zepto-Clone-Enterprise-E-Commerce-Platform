package com.zepto.inventory.dto;

/**
 * A product and a quantity, used for stock reservations.
 *
 * @param productId product id
 * @param quantity units, positive
 */
public record StockLine(Long productId, int quantity) {}

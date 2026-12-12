package com.zepto.cart.dto;

import java.math.BigDecimal;

/**
 * One cart line priced with the current product price.
 *
 * @param productId product id
 * @param productName product name
 * @param imageUrl primary image, may be {@code null}
 * @param unit pack size
 * @param unitPrice current effective price
 * @param quantity quantity
 * @param lineTotal unit price times quantity
 * @param available whether the product can still be bought
 */
public record CartItemResponse(
    Long productId,
    String productName,
    String imageUrl,
    String unit,
    BigDecimal unitPrice,
    int quantity,
    BigDecimal lineTotal,
    boolean available) {}

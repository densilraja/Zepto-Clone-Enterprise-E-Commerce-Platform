package com.zepto.analytics.dto;

import java.math.BigDecimal;

/**
 * A best-selling product.
 *
 * @param productId product id
 * @param productName name at the time of sale
 * @param unitsSold units sold
 * @param revenue revenue in INR
 */
public record TopProduct(Long productId, String productName, long unitsSold, BigDecimal revenue) {}

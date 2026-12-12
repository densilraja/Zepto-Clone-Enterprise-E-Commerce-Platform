package com.zepto.analytics.dto;

import java.math.BigDecimal;

/**
 * Revenue figures for a date range. Only orders that were paid and not cancelled count.
 *
 * @param revenue total revenue in INR
 * @param orders number of orders
 * @param averageOrderValue revenue divided by orders, or zero
 * @param unitsSold units across all order lines
 */
public record SalesSummary(
    BigDecimal revenue, long orders, BigDecimal averageOrderValue, long unitsSold) {}

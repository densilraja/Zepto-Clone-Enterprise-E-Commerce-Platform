package com.zepto.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Revenue of one UTC day.
 *
 * @param date the day
 * @param revenue revenue in INR
 * @param orders number of orders
 */
public record DailySales(LocalDate date, BigDecimal revenue, long orders) {}

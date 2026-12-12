package com.zepto.analytics.repository;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Raw daily aggregate row.
 *
 * @param date UTC day
 * @param revenue revenue
 * @param orders order count
 */
public record DailyRow(LocalDate date, BigDecimal revenue, Long orders) {}

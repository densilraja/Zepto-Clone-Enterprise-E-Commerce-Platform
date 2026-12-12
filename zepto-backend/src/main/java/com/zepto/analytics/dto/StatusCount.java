package com.zepto.analytics.dto;

import com.zepto.order.entity.OrderStatus;

/**
 * Number of orders in one status.
 *
 * @param status the status
 * @param count number of orders
 */
public record StatusCount(OrderStatus status, long count) {}

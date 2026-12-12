package com.zepto.order.service;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Order settings ({@code app.orders.*}).
 *
 * @param paymentTimeout how long an unpaid order keeps its stock reservation
 * @param expiryBatchSize how many expired orders one job run processes
 */
@Validated
@ConfigurationProperties(prefix = "app.orders")
public record OrderProperties(@NotNull Duration paymentTimeout, @Positive int expiryBatchSize) {}

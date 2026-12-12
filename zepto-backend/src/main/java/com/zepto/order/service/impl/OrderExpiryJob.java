package com.zepto.order.service.impl;

import com.zepto.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically fails unpaid orders whose payment window has passed, releasing their stock. With
 * several instances the job may run concurrently; optimistic locking on orders makes a duplicate
 * run harmless (one update wins, the other is skipped).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderExpiryJob {

  private final OrderService orderService;

  /** Runs every minute by default ({@code app.orders.expiry-interval}). */
  @Scheduled(fixedDelayString = "${app.orders.expiry-interval:PT1M}")
  public void expire() {
    try {
      orderService.expireUnpaidOrders();
    } catch (org.springframework.dao.OptimisticLockingFailureException ex) {
      log.info("Order expiry raced with another update; will retry on the next run");
    }
  }
}

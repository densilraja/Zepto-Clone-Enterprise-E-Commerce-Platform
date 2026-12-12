package com.zepto.payment.service.impl;

import com.zepto.common.exception.BusinessException;
import com.zepto.order.event.OrderCancelledEvent;
import com.zepto.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Requests refunds for cancelled, paid orders once the cancellation has committed, outside the
 * request thread, so a gateway outage never blocks or rolls back a cancellation.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RefundListener {

  private final PaymentService paymentService;

  /**
   * Refunds the order if it was paid.
   *
   * @param event the cancellation
   */
  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onOrderCancelled(OrderCancelledEvent event) {
    if (!event.refundRequired()) {
      return;
    }
    try {
      paymentService.refundOrder(event.orderId());
    } catch (BusinessException ex) {
      log.error("Refund for order {} failed; retry from the admin console", event.orderId(), ex);
    }
  }
}

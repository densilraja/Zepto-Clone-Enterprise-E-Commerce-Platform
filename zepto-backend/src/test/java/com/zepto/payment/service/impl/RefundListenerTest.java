package com.zepto.payment.service.impl;

import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.zepto.common.exception.PaymentException;
import com.zepto.order.event.OrderCancelledEvent;
import com.zepto.payment.service.PaymentService;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link RefundListener}, including the path where a refund fails. */
class RefundListenerTest {

  private final PaymentService payments = mock(PaymentService.class);
  private final RefundListener listener = new RefundListener(payments);

  @Test
  void refundsOnlyWhenRequired() {
    listener.onOrderCancelled(new OrderCancelledEvent(1L, false));
    verify(payments, never()).refundOrder(1L);
    listener.onOrderCancelled(new OrderCancelledEvent(2L, true));
    verify(payments).refundOrder(2L);
  }

  @Test
  void gatewayFailuresAreLoggedNotThrown() {
    willThrow(new PaymentException("down", null)).given(payments).refundOrder(3L);
    listener.onOrderCancelled(new OrderCancelledEvent(3L, true));
    verify(payments).refundOrder(3L);
  }
}

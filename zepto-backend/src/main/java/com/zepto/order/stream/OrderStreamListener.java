package com.zepto.order.stream;

import com.zepto.order.event.OrderStatusChangedEvent;
import com.zepto.payment.event.PaymentSucceededEvent;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Bridges committed domain events to live {@link OrderEventStreamService} SSE subscribers. */
@Component
@RequiredArgsConstructor
public class OrderStreamListener {

  private final OrderEventStreamService streamService;
  private final Clock clock;

  /**
   * Pushes an {@code order.status} SSE event after an order status transition commits.
   *
   * @param event status change event
   */
  @Async
  @TransactionalEventListener
  public void on(OrderStatusChangedEvent event) {
    streamService.publish(
        new OrderStreamEvent(
            event.orderId(),
            event.orderNumber(),
            "order.status",
            event.current().name(),
            clock.instant(),
            "Order status updated to " + event.current().name()));
  }

  /**
   * Pushes a {@code payment.succeeded} SSE event after payment verification commits.
   *
   * @param event payment succeeded event
   */
  @Async
  @TransactionalEventListener
  public void on(PaymentSucceededEvent event) {
    streamService.publish(
        new OrderStreamEvent(
            event.orderId(),
            event.orderNumber(),
            "payment.succeeded",
            "PAID",
            event.paidAt() == null ? clock.instant() : event.paidAt(),
            "Payment verified (" + event.razorpayPaymentId() + ")"));
  }
}

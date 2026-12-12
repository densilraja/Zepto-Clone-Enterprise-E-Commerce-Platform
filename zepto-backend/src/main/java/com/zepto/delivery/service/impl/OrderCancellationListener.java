package com.zepto.delivery.service.impl;

import com.zepto.delivery.service.DeliveryService;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.event.OrderStatusChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Cancels the delivery of an order in the same transaction as the order's cancellation, so that a
 * partner is never left waiting on a cancelled order.
 */
@Component
@RequiredArgsConstructor
public class OrderCancellationListener {

  private final DeliveryService deliveryService;

  /**
   * Reacts to order status changes.
   *
   * @param event the status change
   */
  @EventListener
  public void onStatusChanged(OrderStatusChangedEvent event) {
    if (event.current() == OrderStatus.CANCELLED) {
      deliveryService.cancelForOrder(event.orderId());
    }
  }
}

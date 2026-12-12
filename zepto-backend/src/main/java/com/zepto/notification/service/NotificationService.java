package com.zepto.notification.service;

import com.zepto.order.event.OrderPlacedEvent;
import com.zepto.order.event.OrderStatusChangedEvent;
import com.zepto.vendor.event.VendorStatusChangedEvent;

/** Turns business events into customer-facing messages. */
public interface NotificationService {

  /**
   * Confirms a new order to the customer.
   *
   * @param event the order
   */
  void orderPlaced(OrderPlacedEvent event);

  /**
   * Tells the customer about an order status change.
   *
   * @param event the change
   */
  void orderStatusChanged(OrderStatusChangedEvent event);

  /**
   * Tells a vendor about a decision on their account.
   *
   * @param event the change
   */
  void vendorStatusChanged(VendorStatusChangedEvent event);
}

package com.zepto.notification.service;

import com.zepto.auth.event.PasswordResetOtpEvent;
import com.zepto.order.event.OrderPlacedEvent;
import com.zepto.order.event.OrderStatusChangedEvent;
import com.zepto.payment.event.PaymentSucceededEvent;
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

  /**
   * Sends a one-time password reset verification code to a user's email.
   *
   * @param event the OTP event
   */
  void passwordResetOtp(PasswordResetOtpEvent event);

  /**
   * Sends a payment confirmation receipt email after a payment succeeds.
   *
   * @param event the payment succeeded event
   */
  void paymentSucceeded(PaymentSucceededEvent event);
}

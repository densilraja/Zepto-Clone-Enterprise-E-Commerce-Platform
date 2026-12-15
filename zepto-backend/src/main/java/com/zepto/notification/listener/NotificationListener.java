package com.zepto.notification.listener;

import com.zepto.auth.event.PasswordResetOtpEvent;
import com.zepto.notification.service.NotificationService;
import com.zepto.order.event.OrderPlacedEvent;
import com.zepto.order.event.OrderStatusChangedEvent;
import com.zepto.payment.event.PaymentSucceededEvent;
import com.zepto.vendor.event.VendorStatusChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends notifications only after the business transaction commits, on the async executor, so a
 * rolled-back order sends nothing and a slow mail server never slows a request.
 */
@Component
@RequiredArgsConstructor
public class NotificationListener {

  private final NotificationService notificationService;

  /**
   * Handles a placed order.
   *
   * @param event the event
   */
  @Async
  @TransactionalEventListener
  public void on(OrderPlacedEvent event) {
    notificationService.orderPlaced(event);
  }

  /**
   * Handles an order status change.
   *
   * @param event the event
   */
  @Async
  @TransactionalEventListener
  public void on(OrderStatusChangedEvent event) {
    notificationService.orderStatusChanged(event);
  }

  /**
   * Handles a vendor status change.
   *
   * @param event the event
   */
  @Async
  @TransactionalEventListener
  public void on(VendorStatusChangedEvent event) {
    notificationService.vendorStatusChanged(event);
  }

  /**
   * Handles a password-reset OTP request.
   *
   * @param event the OTP event
   */
  @Async
  @TransactionalEventListener
  public void on(PasswordResetOtpEvent event) {
    notificationService.passwordResetOtp(event);
  }

  /**
   * Handles a verified or captured payment.
   *
   * @param event the payment succeeded event
   */
  @Async
  @TransactionalEventListener
  public void on(PaymentSucceededEvent event) {
    notificationService.paymentSucceeded(event);
  }
}

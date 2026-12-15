package com.zepto.notification.service.impl;

import com.zepto.auth.event.PasswordResetOtpEvent;
import com.zepto.notification.NotificationProperties;
import com.zepto.notification.channel.EmailSender;
import com.zepto.notification.channel.SmsSender;
import com.zepto.notification.service.NotificationService;
import com.zepto.notification.template.EmailTemplate;
import com.zepto.notification.template.EmailTemplateRenderer;
import com.zepto.notification.template.RenderedEmail;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.event.OrderPlacedEvent;
import com.zepto.order.event.OrderStatusChangedEvent;
import com.zepto.vendor.event.VendorStatusChangedEvent;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Default {@link NotificationService}. */
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

  /** Order statuses worth an SMS as well as an email. */
  private static final Set<OrderStatus> SMS_STATUSES =
      Set.of(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED, OrderStatus.CANCELLED);

  private final EmailSender emailSender;
  private final SmsSender smsSender;
  private final EmailTemplateRenderer renderer;
  private final NotificationProperties properties;

  /** {@inheritDoc} */
  @Override
  public void orderPlaced(OrderPlacedEvent event) {
    send(
        event.email(),
        EmailTemplate.ORDER_PLACED,
        Map.of(
            "orderNumber", event.orderNumber(),
            "totalAmount", event.totalAmount().toPlainString(),
            "supportAddress", properties.supportAddress()));
  }

  /** {@inheritDoc} */
  @Override
  public void orderStatusChanged(OrderStatusChangedEvent event) {
    String status = humanize(event.current());
    send(
        event.email(),
        EmailTemplate.ORDER_STATUS_CHANGED,
        Map.of(
            "orderNumber", event.orderNumber(),
            "status", status,
            "supportAddress", properties.supportAddress()));
    if (SMS_STATUSES.contains(event.current()) && event.phone() != null) {
      smsSender.send(event.phone(), "Zepto order " + event.orderNumber() + " is " + status + ".");
    }
  }

  /** {@inheritDoc} */
  @Override
  public void vendorStatusChanged(VendorStatusChangedEvent event) {
    EmailTemplate template =
        switch (event.status()) {
          case APPROVED -> EmailTemplate.VENDOR_APPROVED;
          case REJECTED -> EmailTemplate.VENDOR_REJECTED;
          case SUSPENDED -> EmailTemplate.VENDOR_SUSPENDED;
          case PENDING -> null;
        };
    if (template != null) {
      send(
          event.email(),
          template,
          Map.of(
              "shopName", event.shopName(),
              "reason", event.reason() == null ? "Not given" : event.reason(),
              "supportAddress", properties.supportAddress()));
    }
  }

  /** {@inheritDoc} */
  @Override
  public void passwordResetOtp(PasswordResetOtpEvent event) {
    send(
        event.email(),
        EmailTemplate.PASSWORD_RESET_OTP,
        Map.of(
            "firstName", event.firstName(),
            "otp", event.otp(),
            "validMinutes", Integer.toString(event.validMinutes()),
            "supportAddress", properties.supportAddress()));
  }

  /**
   * Renders and sends one email.
   *
   * @param to recipient
   * @param template template
   * @param values placeholder values
   */
  private void send(String to, EmailTemplate template, Map<String, String> values) {
    RenderedEmail email = renderer.render(template, values);
    emailSender.send(to, email.subject(), email.body());
  }

  /**
   * Turns {@code OUT_FOR_DELIVERY} into {@code out for delivery}.
   *
   * @param status the status
   * @return a readable label
   */
  static String humanize(OrderStatus status) {
    return status.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
  }
}

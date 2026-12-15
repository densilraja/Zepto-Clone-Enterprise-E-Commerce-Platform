package com.zepto.notification.listener;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.common.outbox.OutboxHandler;
import com.zepto.notification.service.NotificationService;
import com.zepto.payment.event.PaymentSucceededEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** {@link OutboxHandler} that replays persisted {@link PaymentSucceededEvent} receipt emails. */
@Component
@RequiredArgsConstructor
public class PaymentEmailOutboxHandler implements OutboxHandler {

  /** Outbox event type key for payment confirmation emails. */
  public static final String EVENT_TYPE = "PAYMENT_SUCCEEDED_EMAIL";

  private final NotificationService notificationService;
  private final ObjectMapper objectMapper;

  /** {@inheritDoc} */
  @Override
  public String eventType() {
    return EVENT_TYPE;
  }

  /** {@inheritDoc} */
  @Override
  public void handle(String payloadJson) {
    try {
      PaymentSucceededEvent event =
          objectMapper.readValue(payloadJson, PaymentSucceededEvent.class);
      notificationService.paymentSucceeded(event);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Malformed payment email outbox payload", ex);
    }
  }
}

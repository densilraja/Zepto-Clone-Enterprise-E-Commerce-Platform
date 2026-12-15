package com.zepto.payment.listener;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.common.outbox.OutboxHandler;
import com.zepto.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** {@link OutboxHandler} that triggers idempotent Razorpay refunds for cancelled paid orders. */
@Component
@RequiredArgsConstructor
public class RefundOutboxHandler implements OutboxHandler {

  /** Outbox event type key for refund dispatch. */
  public static final String EVENT_TYPE = "ORDER_REFUND_REQUESTED";

  private final PaymentService paymentService;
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
      RefundPayload payload = objectMapper.readValue(payloadJson, RefundPayload.class);
      paymentService.refundOrder(payload.orderId());
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Malformed refund outbox payload", ex);
    }
  }

  /**
   * Serialized outbox payload for a refund request.
   *
   * @param orderId order id to refund
   */
  public record RefundPayload(Long orderId) {}
}

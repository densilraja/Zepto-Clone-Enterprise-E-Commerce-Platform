package com.zepto.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.zepto.notification.listener.PaymentEmailOutboxHandler;
import com.zepto.notification.service.NotificationService;
import com.zepto.payment.event.PaymentSucceededEvent;
import com.zepto.payment.listener.RefundOutboxHandler;
import com.zepto.payment.listener.RefundOutboxHandler.RefundPayload;
import com.zepto.payment.service.PaymentService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link OutboxService}, {@link RefundOutboxHandler}, and {@link
 * PaymentEmailOutboxHandler}.
 */
@ExtendWith(MockitoExtension.class)
class OutboxServiceAndHandlersTest {

  private static final Instant NOW = Instant.parse("2026-01-15T12:00:00Z");
  private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

  private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();

  @Mock private OutboxEventRepository repository;
  @Mock private PaymentService paymentService;
  @Mock private NotificationService notificationService;

  @Test
  @DisplayName("OutboxService.enqueue serializes payload and saves a PENDING OutboxEvent")
  void enqueueSerializesPayloadAndPersistsPendingEvent() {
    OutboxService service = new OutboxService(repository, objectMapper, FIXED_CLOCK);
    when(repository.save(any(OutboxEvent.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    OutboxEvent saved =
        service.enqueue("Order", "42", RefundOutboxHandler.EVENT_TYPE, new RefundPayload(42L));

    assertThat(saved.getAggregateType()).isEqualTo("Order");
    assertThat(saved.getAggregateId()).isEqualTo("42");
    assertThat(saved.getEventType()).isEqualTo(RefundOutboxHandler.EVENT_TYPE);
    assertThat(saved.getPayload()).isEqualTo("{\"orderId\":42}");
    assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);
    assertThat(saved.getAttempts()).isZero();
    assertThat(saved.getNextAttemptAt()).isEqualTo(NOW);
    assertThat(saved.getCreatedAt()).isEqualTo(NOW);
    assertThat(saved.getUpdatedAt()).isEqualTo(NOW);
    assertThat(saved.getProcessedAt()).isNull();
    verify(repository).save(saved);
  }

  @Test
  @DisplayName("OutboxService.enqueue wraps JsonProcessingException in IllegalStateException")
  void enqueueThrowsIllegalStateExceptionOnSerializationFailure() throws Exception {
    ObjectMapper failingMapper = mock(ObjectMapper.class);
    JsonProcessingException cause = new JsonProcessingException("cannot serialize") {};
    when(failingMapper.writeValueAsString(any())).thenThrow(cause);

    OutboxService service = new OutboxService(repository, failingMapper, FIXED_CLOCK);

    assertThatThrownBy(() -> service.enqueue("Order", "42", "TEST_EVENT", new Object()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("TEST_EVENT")
        .hasCause(cause);

    verifyNoInteractions(repository);
  }

  @Test
  @DisplayName("RefundOutboxHandler deserializes RefundPayload and invokes PaymentService")
  void refundHandlerDeserializesPayloadAndTriggersRefund() {
    RefundOutboxHandler handler = new RefundOutboxHandler(paymentService, objectMapper);

    assertThat(handler.eventType()).isEqualTo(RefundOutboxHandler.EVENT_TYPE);

    handler.handle("{\"orderId\":42}");

    verify(paymentService).refundOrder(42L);
  }

  @Test
  @DisplayName("RefundOutboxHandler throws IllegalStateException on malformed JSON")
  void refundHandlerThrowsOnMalformedJson() {
    RefundOutboxHandler handler = new RefundOutboxHandler(paymentService, objectMapper);

    assertThatThrownBy(() -> handler.handle("{not-valid-json"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Malformed refund outbox payload")
        .hasCauseInstanceOf(JsonProcessingException.class);

    verifyNoInteractions(paymentService);
  }

  @Test
  @DisplayName("PaymentEmailOutboxHandler deserializes PaymentSucceededEvent and sends email")
  void paymentEmailHandlerDeserializesEventAndNotifies() throws Exception {
    PaymentEmailOutboxHandler handler =
        new PaymentEmailOutboxHandler(notificationService, objectMapper);

    assertThat(handler.eventType()).isEqualTo(PaymentEmailOutboxHandler.EVENT_TYPE);

    PaymentSucceededEvent event =
        new PaymentSucceededEvent(
            12L,
            9L,
            "ZPT-2026-009",
            "asha@example.com",
            new BigDecimal("199.50"),
            "pay_rzp_123",
            "upi",
            NOW);
    String json = objectMapper.writeValueAsString(event);

    handler.handle(json);

    verify(notificationService).paymentSucceeded(event);
  }

  @Test
  @DisplayName("PaymentEmailOutboxHandler throws IllegalStateException on malformed JSON")
  void paymentEmailHandlerThrowsOnMalformedJson() {
    PaymentEmailOutboxHandler handler =
        new PaymentEmailOutboxHandler(notificationService, objectMapper);

    assertThatThrownBy(() -> handler.handle("{broken"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Malformed payment email outbox payload")
        .hasCauseInstanceOf(JsonProcessingException.class);

    verifyNoInteractions(notificationService);
  }
}

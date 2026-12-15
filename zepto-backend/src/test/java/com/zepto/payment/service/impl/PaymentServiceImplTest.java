package com.zepto.payment.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.PaymentException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.money.MoneyUtils;
import com.zepto.common.web.PageResponse;
import com.zepto.order.entity.Order;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.service.OrderService;
import com.zepto.payment.dto.PaymentResponse;
import com.zepto.payment.dto.VerifyPaymentRequest;
import com.zepto.payment.entity.Payment;
import com.zepto.payment.entity.PaymentStatus;
import com.zepto.payment.entity.PaymentWebhookEvent;
import com.zepto.payment.event.PaymentSucceededEvent;
import com.zepto.payment.gateway.PaymentGateway;
import com.zepto.payment.mapper.PaymentMapper;
import com.zepto.payment.repository.PaymentRepository;
import com.zepto.payment.repository.PaymentWebhookEventRepository;
import com.zepto.support.Entities;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

/** Unit tests for {@link PaymentServiceImpl}. */
@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-06-15T10:00:00Z");
  private static final Long CUSTOMER_ID = 7L;
  private static final Long ORDER_ID = 500L;
  private static final String KEY_ID = "rzp_test_key";
  private static final String VALID_SIG = "a".repeat(64);

  @Mock private PaymentRepository paymentRepository;
  @Mock private PaymentWebhookEventRepository webhookEventRepository;
  @Mock private OrderService orderService;
  @Mock private PaymentGateway gateway;
  @Mock private PaymentMapper paymentMapper;
  @Mock private ApplicationEventPublisher events;

  private SimpleMeterRegistry meterRegistry;
  private PaymentServiceImpl service;

  @BeforeEach
  void setUp() {
    meterRegistry = new SimpleMeterRegistry();
    TransactionTemplate txTemplate =
        new TransactionTemplate() {
          @Override
          public <T> T execute(TransactionCallback<T> action) {
            return action.doInTransaction(new SimpleTransactionStatus());
          }
        };
    service =
        new PaymentServiceImpl(
            paymentRepository,
            webhookEventRepository,
            orderService,
            gateway,
            paymentMapper,
            new ObjectMapper(),
            txTemplate,
            meterRegistry,
            events,
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  @DisplayName("createPayment creates a Razorpay order and saves a CREATED payment")
  void createPayment_validPendingOrder_createsGatewayOrderAndSavesPayment() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.50"));
    PaymentResponse expected = paymentResponse(900L, PaymentStatus.CREATED);
    when(orderService.require(ORDER_ID)).thenReturn(order);
    when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.empty());
    when(gateway.createOrder("ZPT-20260615-001", 25050L, MoneyUtils.CURRENCY))
        .thenReturn("order_rzp_123");
    when(gateway.publicKeyId()).thenReturn(KEY_ID);
    when(paymentRepository.save(any(Payment.class)))
        .thenAnswer(inv -> Entities.withId(inv.getArgument(0), 900L));
    when(paymentMapper.toResponse(any(Payment.class), eq(KEY_ID))).thenReturn(expected);

    PaymentResponse result = service.createPayment(CUSTOMER_ID, ORDER_ID);

    assertThat(result).isEqualTo(expected);
    verify(gateway).createOrder("ZPT-20260615-001", 25050L, MoneyUtils.CURRENCY);
    verify(paymentRepository).save(any(Payment.class));
  }

  @Test
  @DisplayName("createPayment returns existing payment idempotently without calling gateway")
  void createPayment_existingPayment_returnsExistingWithoutCallingGateway() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment existing = payment(900L, order, PaymentStatus.CREATED);
    PaymentResponse expected = paymentResponse(900L, PaymentStatus.CREATED);
    when(orderService.require(ORDER_ID)).thenReturn(order);
    when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(existing));
    when(gateway.publicKeyId()).thenReturn(KEY_ID);
    when(paymentMapper.toResponse(existing, KEY_ID)).thenReturn(expected);

    PaymentResponse result = service.createPayment(CUSTOMER_ID, ORDER_ID);

    assertThat(result).isEqualTo(expected);
    verify(gateway, never()).createOrder(any(), anyLong(), any());
    verify(paymentRepository, never()).save(any());
  }

  @Test
  @DisplayName("createPayment throws ResourceNotFoundException when order belongs to another user")
  void createPayment_wrongOwner_throwsResourceNotFound() {
    Order order = pendingOrder(999L, new BigDecimal("250.00"));
    when(orderService.require(ORDER_ID)).thenReturn(order);

    assertThatThrownBy(() -> service.createPayment(CUSTOMER_ID, ORDER_ID))
        .isInstanceOf(ResourceNotFoundException.class);
    verifyNoInteractions(gateway);
  }

  @Test
  @DisplayName("createPayment rejects orders that are not in PENDING_PAYMENT status")
  void createPayment_orderNotPendingPayment_throwsBusinessException() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    order.transitionTo(OrderStatus.PAYMENT_SUCCESS, NOW);
    when(orderService.require(ORDER_ID)).thenReturn(order);
    when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.createPayment(CUSTOMER_ID, ORDER_ID))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
    verifyNoInteractions(gateway);
  }

  @Test
  @DisplayName("verifyPayment marks payment SUCCESS, notifies order, publishes event, and meters")
  void verifyPayment_validSignature_succeeds() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.CREATED);
    VerifyPaymentRequest request =
        new VerifyPaymentRequest("order_rzp_123", "pay_rzp_456", VALID_SIG);
    PaymentResponse expected = paymentResponse(900L, PaymentStatus.SUCCESS);

    when(paymentRepository.findByRazorpayOrderId("order_rzp_123")).thenReturn(Optional.of(payment));
    when(gateway.isPaymentSignatureValid("order_rzp_123", "pay_rzp_456", VALID_SIG))
        .thenReturn(true);
    when(gateway.publicKeyId()).thenReturn(KEY_ID);
    when(paymentMapper.toResponse(payment, KEY_ID)).thenReturn(expected);

    PaymentResponse result = service.verifyPayment(CUSTOMER_ID, request);

    assertThat(result).isEqualTo(expected);
    assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    assertThat(payment.getRazorpayPaymentId()).isEqualTo("pay_rzp_456");
    assertThat(payment.getPaidAt()).isEqualTo(NOW);
    verify(orderService).markPaid(ORDER_ID);
    verify(events).publishEvent(any(PaymentSucceededEvent.class));
    assertThat(meterRegistry.counter(PaymentServiceImpl.PAYMENTS_SUCCEEDED).count()).isEqualTo(1.0);
  }

  @Test
  @DisplayName(
      "verifyPayment marks payment FAILED and throws PaymentException on invalid signature")
  void verifyPayment_invalidSignature_marksFailedAndThrows() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.CREATED);
    VerifyPaymentRequest request =
        new VerifyPaymentRequest("order_rzp_123", "pay_rzp_456", VALID_SIG);

    when(paymentRepository.findByRazorpayOrderId("order_rzp_123")).thenReturn(Optional.of(payment));
    when(gateway.isPaymentSignatureValid("order_rzp_123", "pay_rzp_456", VALID_SIG))
        .thenReturn(false);

    assertThatThrownBy(() -> service.verifyPayment(CUSTOMER_ID, request))
        .isInstanceOf(PaymentException.class)
        .extracting(ex -> ((PaymentException) ex).getErrorCode())
        .isEqualTo(ErrorCode.PAYMENT_VERIFICATION_FAILED);
    assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
    verify(orderService).markPaymentFailed(ORDER_ID, "Signature verification failed");
    assertThat(meterRegistry.counter(PaymentServiceImpl.PAYMENTS_FAILED).count()).isEqualTo(1.0);
  }

  @Test
  @DisplayName("verifyPayment returns idempotently when already paid with same payment id")
  void verifyPayment_alreadyPaidSamePaymentId_returnsIdempotently() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.SUCCESS);
    payment.setRazorpayPaymentId("pay_rzp_456");
    VerifyPaymentRequest request =
        new VerifyPaymentRequest("order_rzp_123", "pay_rzp_456", VALID_SIG);
    PaymentResponse expected = paymentResponse(900L, PaymentStatus.SUCCESS);

    when(paymentRepository.findByRazorpayOrderId("order_rzp_123")).thenReturn(Optional.of(payment));
    when(gateway.publicKeyId()).thenReturn(KEY_ID);
    when(paymentMapper.toResponse(payment, KEY_ID)).thenReturn(expected);

    PaymentResponse result = service.verifyPayment(CUSTOMER_ID, request);

    assertThat(result).isEqualTo(expected);
    verify(gateway, never()).isPaymentSignatureValid(any(), any(), any());
    verifyNoInteractions(orderService, events);
  }

  @Test
  @DisplayName(
      "verifyPayment throws PaymentException when already paid with a different payment id")
  void verifyPayment_alreadyPaidDifferentPaymentId_throwsPaymentException() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.SUCCESS);
    payment.setRazorpayPaymentId("pay_original");
    VerifyPaymentRequest request =
        new VerifyPaymentRequest("order_rzp_123", "pay_different", VALID_SIG);

    when(paymentRepository.findByRazorpayOrderId("order_rzp_123")).thenReturn(Optional.of(payment));

    assertThatThrownBy(() -> service.verifyPayment(CUSTOMER_ID, request))
        .isInstanceOf(PaymentException.class)
        .extracting(ex -> ((PaymentException) ex).getErrorCode())
        .isEqualTo(ErrorCode.PAYMENT_VERIFICATION_FAILED);
  }

  @Test
  @DisplayName("verifyPayment rejects verification of a FAILED payment")
  void verifyPayment_failedPayment_throwsBusinessException() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.FAILED);
    VerifyPaymentRequest request =
        new VerifyPaymentRequest("order_rzp_123", "pay_rzp_456", VALID_SIG);

    when(paymentRepository.findByRazorpayOrderId("order_rzp_123")).thenReturn(Optional.of(payment));

    assertThatThrownBy(() -> service.verifyPayment(CUSTOMER_ID, request))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
  }

  @Test
  @DisplayName(
      "verifyPayment throws ResourceNotFoundException when payment belongs to another user")
  void verifyPayment_wrongOwner_throwsResourceNotFound() {
    Order order = pendingOrder(999L, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.CREATED);
    VerifyPaymentRequest request =
        new VerifyPaymentRequest("order_rzp_123", "pay_rzp_456", VALID_SIG);

    when(paymentRepository.findByRazorpayOrderId("order_rzp_123")).thenReturn(Optional.of(payment));

    assertThatThrownBy(() -> service.verifyPayment(CUSTOMER_ID, request))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("getForOrder returns mapped payment for the owning customer")
  void getForOrder_ownedPayment_returnsResponse() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.CREATED);
    PaymentResponse expected = paymentResponse(900L, PaymentStatus.CREATED);
    when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));
    when(gateway.publicKeyId()).thenReturn(KEY_ID);
    when(paymentMapper.toResponse(payment, KEY_ID)).thenReturn(expected);

    assertThat(service.getForOrder(CUSTOMER_ID, ORDER_ID)).isEqualTo(expected);
  }

  @Test
  @DisplayName("getForOrder throws ResourceNotFoundException for another user's payment")
  void getForOrder_wrongOwner_throwsResourceNotFound() {
    Order order = pendingOrder(999L, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.CREATED);
    when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));

    assertThatThrownBy(() -> service.getForOrder(CUSTOMER_ID, ORDER_ID))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("list returns paginated payments filtered by status")
  void list_returnsMappedPage() {
    Pageable pageable = PageRequest.of(0, 10);
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.SUCCESS);
    PaymentResponse mapped = paymentResponse(900L, PaymentStatus.SUCCESS);
    when(paymentRepository.search(PaymentStatus.SUCCESS, pageable))
        .thenReturn(new PageImpl<>(List.of(payment), pageable, 1));
    when(gateway.publicKeyId()).thenReturn(KEY_ID);
    when(paymentMapper.toResponse(payment, KEY_ID)).thenReturn(mapped);

    PageResponse<PaymentResponse> page = service.list(PaymentStatus.SUCCESS, pageable);

    assertThat(page.content()).containsExactly(mapped);
  }

  @Test
  @DisplayName("handleWebhook rejects payloads with invalid signature")
  void handleWebhook_invalidSignature_throwsPaymentException() {
    when(gateway.isWebhookSignatureValid("{}", "bad-sig")).thenReturn(false);

    assertThatThrownBy(() -> service.handleWebhook("{}", "bad-sig", "evt_1"))
        .isInstanceOf(PaymentException.class)
        .extracting(ex -> ((PaymentException) ex).getErrorCode())
        .isEqualTo(ErrorCode.INVALID_WEBHOOK_SIGNATURE);
    verifyNoInteractions(webhookEventRepository, paymentRepository);
  }

  @Test
  @DisplayName("handleWebhook throws MALFORMED_REQUEST when payload is not valid JSON")
  void handleWebhook_malformedJson_throwsBusinessException() {
    when(gateway.isWebhookSignatureValid("not-json", VALID_SIG)).thenReturn(true);

    assertThatThrownBy(() -> service.handleWebhook("not-json", VALID_SIG, "evt_1"))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.MALFORMED_REQUEST);
  }

  @Test
  @DisplayName("handleWebhook ignores duplicate webhook deliveries")
  void handleWebhook_duplicateEvent_isIgnored() {
    String payload = "{\"event\":\"payment.captured\"}";
    when(gateway.isWebhookSignatureValid(payload, VALID_SIG)).thenReturn(true);
    when(webhookEventRepository.existsByEventId("evt_dup")).thenReturn(true);

    service.handleWebhook(payload, VALID_SIG, "evt_dup");

    verify(webhookEventRepository, never()).save(any());
    verifyNoInteractions(paymentRepository, orderService, events);
  }

  @Test
  @DisplayName("handleWebhook processes payment.captured and marks payment SUCCESS")
  void handleWebhook_paymentCaptured_succeedsCreatedPayment() {
    String payload =
        """
        {
          "event": "payment.captured",
          "payload": {
            "payment": {
              "entity": {
                "id": "pay_rzp_789",
                "order_id": "order_rzp_123",
                "method": "upi"
              }
            }
          }
        }
        """;
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.CREATED);
    when(gateway.isWebhookSignatureValid(payload, VALID_SIG)).thenReturn(true);
    when(webhookEventRepository.existsByEventId("evt_cap")).thenReturn(false);
    when(paymentRepository.findByRazorpayOrderId("order_rzp_123")).thenReturn(Optional.of(payment));

    service.handleWebhook(payload, VALID_SIG, "evt_cap");

    assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    assertThat(payment.getMethod()).isEqualTo("upi");
    verify(webhookEventRepository).save(any(PaymentWebhookEvent.class));
    verify(orderService).markPaid(ORDER_ID);
    verify(events).publishEvent(any(PaymentSucceededEvent.class));
  }

  @Test
  @DisplayName("handleWebhook processes payment.failed and marks payment FAILED")
  void handleWebhook_paymentFailed_failsCreatedPayment() {
    String payload =
        """
        {
          "event": "payment.failed",
          "payload": {
            "payment": {
              "entity": {
                "order_id": "order_rzp_123",
                "error_description": "Insufficient funds"
              }
            }
          }
        }
        """;
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.CREATED);
    when(gateway.isWebhookSignatureValid(payload, VALID_SIG)).thenReturn(true);
    when(webhookEventRepository.existsByEventId("evt_fail")).thenReturn(false);
    when(paymentRepository.findByRazorpayOrderId("order_rzp_123")).thenReturn(Optional.of(payment));

    service.handleWebhook(payload, VALID_SIG, "evt_fail");

    assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
    assertThat(payment.getFailureReason()).isEqualTo("Insufficient funds");
    verify(orderService).markPaymentFailed(ORDER_ID, "Insufficient funds");
  }

  @Test
  @DisplayName("handleWebhook processes refund.processed and notifies orderService")
  void handleWebhook_refundProcessed_marksRefundedAndNotifiesOrder() {
    String payload =
        """
        {
          "event": "refund.processed",
          "payload": {
            "refund": {
              "entity": {
                "id": "rfnd_999",
                "payment_id": "pay_rzp_456"
              }
            }
          }
        }
        """;
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.REFUND_PENDING);
    payment.setRazorpayPaymentId("pay_rzp_456");
    when(gateway.isWebhookSignatureValid(payload, VALID_SIG)).thenReturn(true);
    when(webhookEventRepository.existsByEventId("evt_ref")).thenReturn(false);
    when(paymentRepository.findByRazorpayPaymentId("pay_rzp_456")).thenReturn(Optional.of(payment));

    service.handleWebhook(payload, VALID_SIG, "evt_ref");

    assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
    assertThat(payment.getRefundId()).isEqualTo("rfnd_999");
    verify(orderService).markRefunded(ORDER_ID);
  }

  @Test
  @DisplayName("handleWebhook derives a stable event id when header is blank")
  void handleWebhook_blankEventId_derivesStableEventId() {
    String payload = "{\"event\":\"order.paid\",\"created_at\":1700000000,\"payload\":{}}";
    when(gateway.isWebhookSignatureValid(payload, VALID_SIG)).thenReturn(true);
    when(webhookEventRepository.existsByEventId(any())).thenReturn(false);

    service.handleWebhook(payload, VALID_SIG, "  ");

    ArgumentCaptor<PaymentWebhookEvent> captor = ArgumentCaptor.forClass(PaymentWebhookEvent.class);
    verify(webhookEventRepository).save(captor.capture());
    assertThat(captor.getValue().getEventId()).startsWith("order.paid:1700000000:");
  }

  @Test
  @DisplayName("refundOrder calls gateway and sets REFUND_PENDING for a SUCCESS payment")
  void refundOrder_successfulPayment_callsGatewayAndSetsRefundPending() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.SUCCESS);
    payment.setRazorpayPaymentId("pay_rzp_456");
    when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));
    when(gateway.refund("pay_rzp_456", 25000L)).thenReturn("rfnd_123");

    service.refundOrder(ORDER_ID);

    assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
    assertThat(payment.getRefundId()).isEqualTo("rfnd_123");
    verify(gateway).refund("pay_rzp_456", 25000L);
  }

  @Test
  @DisplayName("refundOrder is a no-op when payment is not in SUCCESS status")
  void refundOrder_nonSuccessPayment_isNoOp() {
    Order order = pendingOrder(CUSTOMER_ID, new BigDecimal("250.00"));
    Payment payment = payment(900L, order, PaymentStatus.FAILED);
    when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));

    service.refundOrder(ORDER_ID);

    assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
    verifyNoInteractions(gateway);
  }

  @Test
  @DisplayName("refundOrder is a no-op when order has no payment record")
  void refundOrder_noPaymentFound_isNoOp() {
    when(paymentRepository.findByOrderId(ORDER_ID)).thenReturn(Optional.empty());

    service.refundOrder(ORDER_ID);

    verifyNoInteractions(gateway);
  }

  private static Order pendingOrder(Long ownerId, BigDecimal total) {
    User user =
        Entities.withId(
            User.builder()
                .firstName("Asha")
                .lastName("Rao")
                .email("asha@zepto.com")
                .passwordHash("hash")
                .phone("9876543210")
                .role(UserRole.USER)
                .build(),
            ownerId);
    Order order =
        Entities.withId(
            Order.builder()
                .orderNumber("ZPT-20260615-001")
                .user(user)
                .recipientName("Asha Rao")
                .deliveryAddress("42B, MG Road")
                .contactNumber("9876543210")
                .paymentDueAt(NOW.plus(Duration.ofMinutes(15)))
                .build(),
            ORDER_ID);
    order.applyTotals(total, BigDecimal.ZERO);
    return order;
  }

  private static Payment payment(Long id, Order order, PaymentStatus status) {
    Payment payment =
        Entities.withId(
            new Payment(order, "order_rzp_123", order.getTotalAmount(), MoneyUtils.CURRENCY), id);
    payment.setStatus(status);
    return payment;
  }

  private static PaymentResponse paymentResponse(Long id, PaymentStatus status) {
    return new PaymentResponse(
        id,
        ORDER_ID,
        "ZPT-20260615-001",
        "order_rzp_123",
        null,
        KEY_ID,
        new BigDecimal("250.00"),
        MoneyUtils.CURRENCY,
        status,
        null,
        null,
        null);
  }
}

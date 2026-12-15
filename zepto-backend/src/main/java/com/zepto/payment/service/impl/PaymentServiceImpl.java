package com.zepto.payment.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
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
import com.zepto.payment.service.PaymentService;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Default {@link PaymentService}.
 *
 * <p>The gateway call in {@link #createPayment} runs outside any database transaction so a slow
 * gateway never holds a connection or row lock; the payment row is saved afterwards in its own
 * transaction. The one-payment-per-order unique key makes concurrent creates safe.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

  static final String PAYMENTS_SUCCEEDED = "zepto.payments.succeeded";
  static final String PAYMENTS_FAILED = "zepto.payments.failed";

  private final PaymentRepository paymentRepository;
  private final PaymentWebhookEventRepository webhookEventRepository;
  private final OrderService orderService;
  private final PaymentGateway gateway;
  private final PaymentMapper paymentMapper;
  private final ObjectMapper objectMapper;
  private final TransactionTemplate transactionTemplate;
  private final MeterRegistry meterRegistry;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public PaymentResponse createPayment(Long customerId, Long orderId) {
    PendingPayment pending =
        Objects.requireNonNull(
            transactionTemplate.execute(status -> prepare(customerId, orderId)),
            "prepare returned null");
    if (pending.existing() != null) {
      return pending.existing();
    }
    String gatewayOrderId =
        gateway.createOrder(pending.orderNumber(), pending.amountPaise(), MoneyUtils.CURRENCY);
    return transactionTemplate.execute(
        status -> {
          Order order = orderService.require(orderId);
          Payment payment =
              paymentRepository.save(
                  new Payment(order, gatewayOrderId, order.getTotalAmount(), MoneyUtils.CURRENCY));
          log.info("Payment {} created for order {}", payment.getId(), order.getOrderNumber());
          return toResponse(payment);
        });
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(noRollbackFor = PaymentException.class)
  public PaymentResponse verifyPayment(Long customerId, VerifyPaymentRequest request) {
    Payment payment =
        paymentRepository
            .findByRazorpayOrderId(request.razorpayOrderId())
            .filter(p -> p.getOrder().getUser().getId().equals(customerId))
            .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    if (payment.getStatus() == PaymentStatus.SUCCESS) {
      if (request.razorpayPaymentId().equals(payment.getRazorpayPaymentId())) {
        return toResponse(payment);
      }
      throw new PaymentException(
          ErrorCode.PAYMENT_VERIFICATION_FAILED, "This order is already paid");
    }
    if (payment.getStatus() != PaymentStatus.CREATED) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION,
          "Payment is " + payment.getStatus() + " and cannot be verified");
    }
    boolean valid =
        gateway.isPaymentSignatureValid(
            request.razorpayOrderId(), request.razorpayPaymentId(), request.razorpaySignature());
    if (!valid) {
      fail(payment, "Signature verification failed");
      throw new PaymentException(
          ErrorCode.PAYMENT_VERIFICATION_FAILED, "Payment signature could not be verified");
    }
    succeed(payment, request.razorpayPaymentId(), request.razorpaySignature(), null);
    return toResponse(payment);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PaymentResponse getForOrder(Long customerId, Long orderId) {
    return paymentRepository
        .findByOrderId(orderId)
        .filter(p -> p.getOrder().getUser().getId().equals(customerId))
        .map(this::toResponse)
        .orElseThrow(() -> new ResourceNotFoundException("No payment for order " + orderId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<PaymentResponse> list(PaymentStatus status, Pageable pageable) {
    return PageResponse.from(paymentRepository.search(status, pageable), this::toResponse);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void handleWebhook(String payload, String signature, String eventId) {
    if (!gateway.isWebhookSignatureValid(payload, signature)) {
      log.warn("Rejected webhook with an invalid signature");
      throw new PaymentException(ErrorCode.INVALID_WEBHOOK_SIGNATURE, "Invalid webhook signature");
    }
    JsonNode root = parse(payload);
    String type = root.path("event").asText("");
    String id = eventId == null || eventId.isBlank() ? deriveEventId(root, type) : eventId;
    if (webhookEventRepository.existsByEventId(id)) {
      log.info("Ignoring duplicate webhook {}", id);
      return;
    }
    webhookEventRepository.save(new PaymentWebhookEvent(id, type, payload, clock.instant()));
    switch (type) {
      case "payment.captured" -> onCaptured(root.path("payload").path("payment").path("entity"));
      case "payment.failed" -> onFailed(root.path("payload").path("payment").path("entity"));
      case "refund.processed" -> onRefunded(root.path("payload").path("refund").path("entity"));
      default -> log.info("Stored webhook {} of unhandled type {}", id, type);
    }
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void refundOrder(Long orderId) {
    Optional<Payment> found = paymentRepository.findByOrderId(orderId);
    if (found.isEmpty() || found.get().getStatus() != PaymentStatus.SUCCESS) {
      log.info("No captured payment to refund for order {}", orderId);
      return;
    }
    Payment payment = found.get();
    String refundId =
        gateway.refund(payment.getRazorpayPaymentId(), MoneyUtils.toPaise(payment.getAmount()));
    payment.setStatus(PaymentStatus.REFUND_PENDING);
    payment.setRefundId(refundId);
    log.info("Refund {} requested for order {}", refundId, orderId);
  }

  /**
   * Loads and checks the order inside a transaction before the gateway call.
   *
   * @param customerId current user
   * @param orderId order id
   * @return what to do next
   */
  private PendingPayment prepare(Long customerId, Long orderId) {
    Order order = orderService.require(orderId);
    if (!order.getUser().getId().equals(customerId)) {
      throw ResourceNotFoundException.of("Order", orderId);
    }
    Optional<Payment> existing = paymentRepository.findByOrderId(orderId);
    if (existing.isPresent()) {
      return new PendingPayment(toResponse(existing.get()), null, 0);
    }
    if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION,
          "Order is " + order.getStatus() + " and cannot be paid");
    }
    return new PendingPayment(
        null, order.getOrderNumber(), MoneyUtils.toPaise(order.getTotalAmount()));
  }

  /**
   * Handles {@code payment.captured}.
   *
   * @param entity payment entity of the webhook
   */
  private void onCaptured(JsonNode entity) {
    paymentRepository
        .findByRazorpayOrderId(entity.path("order_id").asText())
        .filter(p -> p.getStatus() == PaymentStatus.CREATED)
        .ifPresent(p -> succeed(p, entity.path("id").asText(), null, textOrNull(entity, "method")));
  }

  /**
   * Handles {@code payment.failed}.
   *
   * @param entity payment entity of the webhook
   */
  private void onFailed(JsonNode entity) {
    paymentRepository
        .findByRazorpayOrderId(entity.path("order_id").asText())
        .filter(p -> p.getStatus() == PaymentStatus.CREATED)
        .ifPresent(p -> fail(p, entity.path("error_description").asText("Payment failed")));
  }

  /**
   * Handles {@code refund.processed}.
   *
   * @param entity refund entity of the webhook
   */
  private void onRefunded(JsonNode entity) {
    paymentRepository
        .findByRazorpayPaymentId(entity.path("payment_id").asText())
        .filter(p -> p.getStatus() != PaymentStatus.REFUNDED)
        .ifPresent(
            p -> {
              p.setStatus(PaymentStatus.REFUNDED);
              p.setRefundId(entity.path("id").asText(p.getRefundId()));
              orderService.markRefunded(p.getOrder().getId());
              log.info("Refund settled for order {}", p.getOrder().getId());
            });
  }

  /**
   * Marks a payment and its order successful.
   *
   * @param payment the payment
   * @param paymentId gateway payment id
   * @param signature checkout signature or {@code null}
   * @param method payment method or {@code null}
   */
  private void succeed(Payment payment, String paymentId, String signature, String method) {
    java.time.Instant paidAt = clock.instant();
    payment.markSucceeded(paymentId, signature, method, paidAt);
    orderService.markPaid(payment.getOrder().getId());
    meterRegistry.counter(PAYMENTS_SUCCEEDED).increment();
    Order order = payment.getOrder();
    events.publishEvent(
        new PaymentSucceededEvent(
            payment.getId(),
            order.getId(),
            order.getOrderNumber(),
            order.getUser().getEmail(),
            payment.getAmount(),
            paymentId,
            method,
            paidAt));
    log.info("Payment verified for order {}", order.getOrderNumber());
  }

  /**
   * Marks a payment and its order failed.
   *
   * @param payment the payment
   * @param reason failure reason
   */
  private void fail(Payment payment, String reason) {
    payment.markFailed(reason);
    orderService.markPaymentFailed(payment.getOrder().getId(), reason);
    meterRegistry.counter(PAYMENTS_FAILED).increment();
    log.warn("Payment failed for order {}: {}", payment.getOrder().getOrderNumber(), reason);
  }

  /**
   * Parses a webhook body.
   *
   * @param payload raw JSON
   * @return the JSON tree
   */
  private JsonNode parse(String payload) {
    try {
      return objectMapper.readTree(payload);
    } catch (JsonProcessingException ex) {
      throw new BusinessException(
          ErrorCode.MALFORMED_REQUEST, "Webhook body is not valid JSON", ex);
    }
  }

  /**
   * Builds a stable event id when the header is missing.
   *
   * @param root webhook JSON
   * @param type event type
   * @return derived id
   */
  private static String deriveEventId(JsonNode root, String type) {
    return type + ":" + root.path("created_at").asText() + ":" + root.path("payload").hashCode();
  }

  /**
   * Reads a text field or {@code null}.
   *
   * @param node JSON node
   * @param field field name
   * @return the text, or {@code null} if missing
   */
  private static String textOrNull(JsonNode node, String field) {
    JsonNode value = node.get(field);
    return value == null || value.isNull() ? null : value.asText();
  }

  /**
   * Maps a payment with the public key id.
   *
   * @param payment the payment
   * @return the response
   */
  private PaymentResponse toResponse(Payment payment) {
    return paymentMapper.toResponse(payment, gateway.publicKeyId());
  }

  /**
   * Result of the pre-gateway check.
   *
   * @param existing existing payment to return as is, or {@code null}
   * @param orderNumber receipt for a new gateway order
   * @param amountPaise amount for a new gateway order
   */
  private record PendingPayment(PaymentResponse existing, String orderNumber, long amountPaise) {}
}

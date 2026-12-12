package com.zepto.payment.gateway;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.zepto.common.exception.PaymentException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

/**
 * {@link PaymentGateway} backed by the Razorpay Java SDK.
 *
 * <p>Gateway calls are retried up to three times with exponential backoff (200 ms, 400 ms) on
 * {@link RazorpayException}; after that a {@link PaymentException} (502) is raised. Creating an
 * order is safe to retry because Razorpay de-duplicates on the receipt.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RazorpayPaymentGateway implements PaymentGateway {

  private final RazorpayClient client;
  private final RazorpayProperties properties;

  /** {@inheritDoc} */
  @Override
  @Retryable(
      retryFor = RazorpayExceptionWrapper.class,
      maxAttempts = 3,
      backoff = @Backoff(delay = 200, multiplier = 2))
  public String createOrder(String receipt, long amountPaise, String currency) {
    JSONObject request = new JSONObject();
    request.put("amount", amountPaise);
    request.put("currency", currency);
    request.put("receipt", receipt);
    request.put("payment_capture", 1);
    try {
      com.razorpay.Order order = client.orders.create(request);
      String id = order.get("id");
      log.info("Created Razorpay order {} for receipt {}", id, receipt);
      return id;
    } catch (RazorpayException ex) {
      log.warn("Razorpay order creation failed for {}: {}", receipt, ex.getMessage());
      throw new RazorpayExceptionWrapper(ex);
    }
  }

  /** {@inheritDoc} */
  @Override
  @Retryable(
      retryFor = RazorpayExceptionWrapper.class,
      maxAttempts = 3,
      backoff = @Backoff(delay = 200, multiplier = 2))
  public String refund(String paymentId, long amountPaise) {
    JSONObject request = new JSONObject();
    request.put("amount", amountPaise);
    request.put("speed", "normal");
    try {
      com.razorpay.Refund refund = client.payments.refund(paymentId, request);
      String id = refund.get("id");
      log.info("Requested Razorpay refund {} for payment {}", id, paymentId);
      return id;
    } catch (RazorpayException ex) {
      log.warn("Razorpay refund failed for {}: {}", paymentId, ex.getMessage());
      throw new RazorpayExceptionWrapper(ex);
    }
  }

  /**
   * Converts exhausted retries into a 502 payment error.
   *
   * @param ex last failure
   * @param receipt receipt of the failed call
   * @param amountPaise amount of the failed call
   * @param currency currency of the failed call
   * @return never returns
   */
  @Recover
  public String recoverCreateOrder(
      RazorpayExceptionWrapper ex, String receipt, long amountPaise, String currency) {
    throw new PaymentException("Payment gateway is unavailable; try again shortly", ex.getCause());
  }

  /**
   * Converts exhausted refund retries into a 502 payment error.
   *
   * @param ex last failure
   * @param paymentId payment of the failed call
   * @param amountPaise amount of the failed call
   * @return never returns
   */
  @Recover
  public String recoverRefund(RazorpayExceptionWrapper ex, String paymentId, long amountPaise) {
    throw new PaymentException("Refund could not be requested from the gateway", ex.getCause());
  }

  /** {@inheritDoc} */
  @Override
  public boolean isPaymentSignatureValid(String orderId, String paymentId, String signature) {
    return SignatureVerifier.matches(orderId + "|" + paymentId, signature, properties.keySecret());
  }

  /** {@inheritDoc} */
  @Override
  public boolean isWebhookSignatureValid(String payload, String signature) {
    return SignatureVerifier.matches(payload, signature, properties.webhookSecret());
  }

  /** {@inheritDoc} */
  @Override
  public String publicKeyId() {
    return properties.keyId();
  }

  /** Unchecked wrapper so Spring Retry can retry the SDK's checked exception. */
  static final class RazorpayExceptionWrapper extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Wraps the SDK exception.
     *
     * @param cause SDK exception
     */
    RazorpayExceptionWrapper(RazorpayException cause) {
      super(cause.getMessage(), cause);
    }
  }
}

package com.zepto.payment.service;

import com.zepto.common.web.PageResponse;
import com.zepto.payment.dto.PaymentResponse;
import com.zepto.payment.dto.VerifyPaymentRequest;
import com.zepto.payment.entity.PaymentStatus;
import org.springframework.data.domain.Pageable;

/** Payment of orders through the gateway. */
public interface PaymentService {

  /**
   * Creates (or returns the existing) gateway order for one of the customer's unpaid orders. The
   * amount is the order's server-side total converted exactly to paise.
   *
   * @param customerId current user
   * @param orderId order id
   * @return the payment with the gateway order id and public key for Checkout
   * @throws com.zepto.common.exception.ResourceNotFoundException if the order is not the customer's
   * @throws com.zepto.common.exception.BusinessException if the order is not awaiting payment
   * @throws com.zepto.common.exception.PaymentException if the gateway fails (502); the order stays
   *     pending
   */
  PaymentResponse createPayment(Long customerId, Long orderId);

  /**
   * Verifies the Checkout callback. A valid signature marks payment and order successful; an
   * invalid one marks them failed and raises 422. Calling again after success is a no-op.
   *
   * @param customerId current user
   * @param request gateway ids and signature
   * @return the payment
   * @throws com.zepto.common.exception.PaymentException with {@code PAYMENT_VERIFICATION_FAILED} if
   *     the signature does not match
   */
  PaymentResponse verifyPayment(Long customerId, VerifyPaymentRequest request);

  /**
   * Returns the payment of one of the customer's orders.
   *
   * @param customerId current user
   * @param orderId order id
   * @return the payment
   */
  PaymentResponse getForOrder(Long customerId, Long orderId);

  /**
   * Lists payments for administrators.
   *
   * @param status optional status filter
   * @param pageable page request
   * @return one page of payments
   */
  PageResponse<PaymentResponse> list(PaymentStatus status, Pageable pageable);

  /**
   * Processes a gateway webhook: verifies the signature, ignores duplicates, stores the raw event
   * and applies {@code payment.captured}, {@code payment.failed} and {@code refund.processed}.
   *
   * @param payload raw body
   * @param signature {@code X-Razorpay-Signature}
   * @param eventId {@code X-Razorpay-Event-Id}
   * @throws com.zepto.common.exception.PaymentException with {@code INVALID_WEBHOOK_SIGNATURE} if
   *     the signature does not match
   */
  void handleWebhook(String payload, String signature, String eventId);

  /**
   * Requests a refund for a cancelled, paid order. Called after the cancellation commits.
   *
   * @param orderId order id
   */
  void refundOrder(Long orderId);
}

package com.zepto.payment.gateway;

/**
 * Port to an online payment gateway. The Razorpay SDK stays behind this interface so services can
 * be tested with a mock and the gateway could be replaced.
 */
public interface PaymentGateway {

  /**
   * Creates a gateway order the customer will pay in Checkout.
   *
   * @param receipt our reference, the order number
   * @param amountPaise amount in paise
   * @param currency ISO currency code
   * @return the gateway order id
   * @throws com.zepto.common.exception.PaymentException if the gateway fails after retries
   */
  String createOrder(String receipt, long amountPaise, String currency);

  /**
   * Requests a full or partial refund.
   *
   * @param paymentId gateway payment id
   * @param amountPaise amount in paise
   * @return the gateway refund id
   * @throws com.zepto.common.exception.PaymentException if the gateway fails after retries
   */
  String refund(String paymentId, long amountPaise);

  /**
   * Verifies the Checkout callback signature, {@code HMAC_SHA256(orderId|paymentId, keySecret)}.
   *
   * @param orderId gateway order id
   * @param paymentId gateway payment id
   * @param signature hex signature from Checkout
   * @return {@code true} if it matches
   */
  boolean isPaymentSignatureValid(String orderId, String paymentId, String signature);

  /**
   * Verifies a webhook signature, {@code HMAC_SHA256(body, webhookSecret)}.
   *
   * @param payload raw request body
   * @param signature value of {@code X-Razorpay-Signature}
   * @return {@code true} if it matches
   */
  boolean isWebhookSignatureValid(String payload, String signature);

  /**
   * Returns the public key id for Checkout.
   *
   * @return the key id
   */
  String publicKeyId();
}

package com.zepto.common.exception;

/**
 * Thrown when the payment gateway fails, times out or rejects a call (502), or when a payment
 * signature does not verify (422).
 */
public class PaymentException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates a gateway failure wrapping the underlying cause.
   *
   * @param message client-safe detail message
   * @param cause exception raised by the gateway SDK
   */
  public PaymentException(String message, Throwable cause) {
    super(ErrorCode.PAYMENT_GATEWAY_ERROR, message, cause);
  }

  /**
   * Creates a payment failure with a specific code.
   *
   * @param errorCode either {@link ErrorCode#PAYMENT_GATEWAY_ERROR} or a verification code
   * @param message client-safe detail message
   */
  public PaymentException(ErrorCode errorCode, String message) {
    super(errorCode, message);
  }
}

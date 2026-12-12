package com.zepto.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Values Razorpay Checkout returns to the browser after a payment.
 *
 * @param razorpayOrderId gateway order id
 * @param razorpayPaymentId gateway payment id
 * @param razorpaySignature hex HMAC signature
 */
public record VerifyPaymentRequest(
    @NotBlank @Size(max = 64) String razorpayOrderId,
    @NotBlank @Size(max = 64) String razorpayPaymentId,
    @NotBlank @Pattern(regexp = "^[0-9a-fA-F]{64}$", message = "must be a 64-character hex string")
        String razorpaySignature) {

  /**
   * Hides the signature.
   *
   * @return a representation without the signature
   */
  @Override
  public String toString() {
    return "VerifyPaymentRequest[razorpayOrderId=" + razorpayOrderId + "]";
  }
}

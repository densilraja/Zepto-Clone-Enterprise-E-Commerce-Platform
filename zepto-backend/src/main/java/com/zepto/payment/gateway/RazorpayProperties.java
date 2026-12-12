package com.zepto.payment.gateway;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Razorpay credentials ({@code app.razorpay.*}); all three are required at start-up.
 *
 * @param keyId API key id ({@code RAZORPAY_KEY_ID}); public, sent to Checkout
 * @param keySecret API key secret ({@code RAZORPAY_KEY_SECRET}); signs payment callbacks
 * @param webhookSecret webhook secret ({@code RAZORPAY_WEBHOOK_SECRET}); signs webhooks
 */
@Validated
@ConfigurationProperties(prefix = "app.razorpay")
public record RazorpayProperties(
    @NotBlank String keyId, @NotBlank String keySecret, @NotBlank String webhookSecret) {

  /**
   * Hides the secrets.
   *
   * @return a representation without secrets
   */
  @Override
  public String toString() {
    return "RazorpayProperties[keyId=" + keyId + ", keySecret=****, webhookSecret=****]";
  }
}

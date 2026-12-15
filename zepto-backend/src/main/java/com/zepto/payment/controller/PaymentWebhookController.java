package com.zepto.payment.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Razorpay webhook receiver. Public, but every call must carry a valid {@code X-Razorpay-Signature}
 * computed with the webhook secret; the raw body is used for verification.
 */
@RestController
@RequestMapping("/api/v1/payments/webhook")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(name = "Payment webhook", description = "Razorpay webhook. Authenticated by signature.")
public class PaymentWebhookController {

  private final PaymentService paymentService;

  /**
   * Receives a webhook.
   *
   * @param signature {@code X-Razorpay-Signature}
   * @param eventId {@code X-Razorpay-Event-Id}
   * @param payload raw JSON body
   * @return 202 when processed or ignored as a duplicate
   */
  @PostMapping
  @Operation(summary = "Receive a Razorpay webhook")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "202",
      description = "Processed or duplicate")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "INVALID_WEBHOOK_SIGNATURE or MISSING_PARAMETER")
  public ResponseEntity<ApiResponse<Void>> receive(
      @RequestHeader("X-Razorpay-Signature") String signature,
      @RequestHeader(name = "X-Razorpay-Event-Id", required = false) String eventId,
      @RequestBody String payload) {
    paymentService.handleWebhook(payload, signature, eventId);
    return ResponseEntity.accepted().body(ApiResponse.ok("Webhook processed successfully"));
  }
}

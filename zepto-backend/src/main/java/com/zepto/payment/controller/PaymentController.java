package com.zepto.payment.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.payment.dto.CreatePaymentRequest;
import com.zepto.payment.dto.PaymentResponse;
import com.zepto.payment.dto.VerifyPaymentRequest;
import com.zepto.payment.service.PaymentService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Paying for my orders with Razorpay Checkout. USER only. */
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@PreAuthorize(Roles.USER)
@Tag(name = "Payments", description = "Pay for my orders with Razorpay. USER only.")
public class PaymentController {

  private final PaymentService paymentService;

  /**
   * Creates the Razorpay order for one of my orders. Repeating the call returns the same payment.
   *
   * @param user current user
   * @param request order id
   * @return 201 with the gateway order id and public key
   */
  @PostMapping
  @Operation(summary = "Start payment of my order")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Payment created (or existing one returned)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "BUSINESS_RULE_VIOLATION (order not payable)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "502",
      description = "PAYMENT_GATEWAY_ERROR")
  public ResponseEntity<ApiResponse<PaymentResponse>> create(
      @CurrentUser AuthenticatedUser user, @Valid @RequestBody CreatePaymentRequest request) {
    PaymentResponse payment = paymentService.createPayment(user.id(), request.orderId());
    return ResponseEntity.created(URI.create("/api/v1/payments/orders/" + payment.orderId()))
        .body(ApiResponse.ok("Payment created successfully", payment));
  }

  /**
   * Verifies the Checkout result.
   *
   * @param user current user
   * @param request ids and signature returned by Checkout
   * @return the verified payment
   */
  @PostMapping("/verify")
  @Operation(summary = "Verify a Razorpay Checkout payment")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Verified (idempotent)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "PAYMENT_VERIFICATION_FAILED")
  public ResponseEntity<ApiResponse<PaymentResponse>> verify(
      @CurrentUser AuthenticatedUser user, @Valid @RequestBody VerifyPaymentRequest request) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Payment verified successfully", paymentService.verifyPayment(user.id(), request)));
  }

  /**
   * Returns the payment of one of my orders.
   *
   * @param user current user
   * @param orderId order id
   * @return the payment
   */
  @GetMapping("/orders/{orderId}")
  @Operation(summary = "Get the payment of my order")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Payment")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<PaymentResponse>> getForOrder(
      @CurrentUser AuthenticatedUser user, @PathVariable Long orderId) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Payment fetched successfully", paymentService.getForOrder(user.id(), orderId)));
  }
}

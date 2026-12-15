package com.zepto.payment.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.common.web.PageResponse;
import com.zepto.payment.dto.PaymentResponse;
import com.zepto.payment.entity.PaymentStatus;
import com.zepto.payment.service.PaymentService;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Payment oversight. ADMIN only. */
@RestController
@RequestMapping("/api/v1/admin/payments")
@RequiredArgsConstructor
@PreAuthorize(Roles.ADMIN)
@Tag(name = "Admin: payments", description = "List payments and retry refunds. ADMIN only.")
public class AdminPaymentController {

  private final PaymentService paymentService;

  /**
   * Lists payments.
   *
   * @param status optional status filter
   * @param pageable page, size (max 100) and sort
   * @return one page of payments
   */
  @GetMapping
  @Operation(summary = "List payments")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of payments")
  public ResponseEntity<ApiResponse<PageResponse<PaymentResponse>>> list(
      @RequestParam(required = false) PaymentStatus status,
      @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
          Pageable pageable) {
    return ResponseEntity.ok(
        ApiResponse.ok("Payments fetched successfully", paymentService.list(status, pageable)));
  }

  /**
   * Retries the refund of a cancelled, paid order.
   *
   * @param orderId order id
   * @return 202
   */
  @PostMapping("/orders/{orderId}/refund")
  @Operation(summary = "Retry the refund of a cancelled order")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "202",
      description = "Refund requested")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "502",
      description = "PAYMENT_GATEWAY_ERROR")
  public ResponseEntity<ApiResponse<Void>> refund(@PathVariable Long orderId) {
    paymentService.refundOrder(orderId);
    return ResponseEntity.accepted().body(ApiResponse.ok("Refund requested successfully"));
  }
}

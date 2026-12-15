package com.zepto.order.controller;

import com.zepto.common.idempotency.IdempotencyService;
import com.zepto.common.web.ApiResponse;
import com.zepto.common.web.PageResponse;
import com.zepto.order.dto.CancelOrderRequest;
import com.zepto.order.dto.OrderResponse;
import com.zepto.order.dto.OrderSummaryResponse;
import com.zepto.order.dto.PlaceOrderRequest;
import com.zepto.order.service.OrderService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The current customer's orders. USER only. */
@Validated
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@PreAuthorize(Roles.USER)
@Tag(name = "Orders", description = "Place, list, view and cancel my orders. USER only.")
public class OrderController {

  private final OrderService orderService;

  /**
   * Places an order from my cart.
   *
   * @param user current user
   * @param idempotencyKey optional key; a retry with the same key returns the same order
   * @param request address and optional coupon
   * @return 201 with {@code Location}
   */
  @PostMapping
  @Operation(summary = "Place an order from my cart")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Order placed, pending payment")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND (address)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "IDEMPOTENCY_KEY_REUSED or CONCURRENT_MODIFICATION")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "CART_EMPTY, INSUFFICIENT_STOCK, PRODUCT_UNAVAILABLE or COUPON_NOT_APPLICABLE")
  public ResponseEntity<ApiResponse<OrderResponse>> place(
      @CurrentUser AuthenticatedUser user,
      @Parameter(description = "Client-generated key, for example a UUID")
          @RequestHeader(name = IdempotencyService.HEADER, required = false)
          @Size(max = IdempotencyService.MAX_KEY_LENGTH)
          String idempotencyKey,
      @Valid @RequestBody PlaceOrderRequest request) {
    OrderResponse order = orderService.placeOrder(user.id(), request, idempotencyKey);
    return ResponseEntity.created(URI.create("/api/v1/orders/" + order.id()))
        .body(ApiResponse.ok("Order placed successfully", order));
  }

  /**
   * Lists my orders.
   *
   * @param user current user
   * @param pageable page, size (max 100) and sort
   * @return one page of orders, newest first
   */
  @GetMapping
  @Operation(summary = "List my orders")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of orders")
  public ResponseEntity<ApiResponse<PageResponse<OrderSummaryResponse>>> list(
      @CurrentUser AuthenticatedUser user,
      @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
          Pageable pageable) {
    return ResponseEntity.ok(
        ApiResponse.ok("Orders fetched successfully", orderService.listMine(user.id(), pageable)));
  }

  /**
   * Returns one of my orders.
   *
   * @param user current user
   * @param orderId order id
   * @return the order
   */
  @GetMapping("/{orderId}")
  @Operation(summary = "Get one of my orders")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Order")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND (or another user's)")
  public ResponseEntity<ApiResponse<OrderResponse>> get(
      @CurrentUser AuthenticatedUser user, @PathVariable Long orderId) {
    return ResponseEntity.ok(
        ApiResponse.ok("Order fetched successfully", orderService.getMine(user.id(), orderId)));
  }

  /**
   * Cancels one of my orders.
   *
   * @param user current user
   * @param orderId order id
   * @param request optional reason
   * @return the cancelled order
   */
  @PostMapping("/{orderId}/cancel")
  @Operation(summary = "Cancel one of my orders")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Cancelled")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "INVALID_STATE_TRANSITION")
  public ResponseEntity<ApiResponse<OrderResponse>> cancel(
      @CurrentUser AuthenticatedUser user,
      @PathVariable Long orderId,
      @Valid @RequestBody(required = false) CancelOrderRequest request) {
    OrderResponse cancelled =
        orderService.cancelMine(user.id(), orderId, request == null ? null : request.reason());
    return ResponseEntity.ok(ApiResponse.ok("Order cancelled successfully", cancelled));
  }
}

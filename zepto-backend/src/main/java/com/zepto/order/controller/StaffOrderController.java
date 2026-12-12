package com.zepto.order.controller;

import com.zepto.common.web.PageResponse;
import com.zepto.order.dto.OrderResponse;
import com.zepto.order.dto.OrderSummaryResponse;
import com.zepto.order.dto.UpdateOrderStatusRequest;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.service.OrderService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Order handling for staff: administrators see every order; vendors see orders containing their
 * products and may confirm and pack them.
 */
@RestController
@RequestMapping("/api/v1/manage/orders")
@RequiredArgsConstructor
@PreAuthorize(Roles.VENDOR_OR_ADMIN)
@Tag(
    name = "Order management",
    description = "List orders and update their status. VENDOR or ADMIN.")
public class StaffOrderController {

  private final OrderService orderService;

  /**
   * Lists orders.
   *
   * @param actor current user
   * @param status optional status filter
   * @param pageable page, size (max 100) and sort
   * @return one page of orders
   */
  @GetMapping
  @Operation(summary = "List orders")
  @ApiResponse(responseCode = "200", description = "Page of orders")
  public PageResponse<OrderSummaryResponse> list(
      @CurrentUser AuthenticatedUser actor,
      @RequestParam(required = false) OrderStatus status,
      @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
          Pageable pageable) {
    return orderService.listForStaff(actor, status, pageable);
  }

  /**
   * Returns one order.
   *
   * @param actor current user
   * @param orderId order id
   * @return the order
   */
  @GetMapping("/{orderId}")
  @Operation(summary = "Get an order")
  @ApiResponse(responseCode = "200", description = "Order")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
  public OrderResponse get(@CurrentUser AuthenticatedUser actor, @PathVariable Long orderId) {
    return orderService.getForStaff(actor, orderId);
  }

  /**
   * Changes the status of an order.
   *
   * @param actor current user
   * @param orderId order id
   * @param request target status
   * @return the updated order
   */
  @PutMapping("/{orderId}/status")
  @Operation(summary = "Update the status of an order")
  @ApiResponse(responseCode = "200", description = "Updated")
  @ApiResponse(responseCode = "403", description = "ACCESS_DENIED (role cannot set this status)")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
  @ApiResponse(responseCode = "409", description = "CONCURRENT_MODIFICATION")
  @ApiResponse(responseCode = "422", description = "INVALID_STATE_TRANSITION")
  public OrderResponse updateStatus(
      @CurrentUser AuthenticatedUser actor,
      @PathVariable Long orderId,
      @Valid @RequestBody UpdateOrderStatusRequest request) {
    return orderService.updateStatusAsStaff(actor, orderId, request.status());
  }
}

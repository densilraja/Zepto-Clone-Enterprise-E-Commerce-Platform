package com.zepto.delivery.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.delivery.dto.DeliveryResponse;
import com.zepto.delivery.service.DeliveryService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Delivery tracking for the customer. USER only. */
@RestController
@RequiredArgsConstructor
@PreAuthorize(Roles.USER)
@Tag(name = "Orders")
public class OrderTrackingController {

  private final DeliveryService deliveryService;

  /**
   * Returns the delivery tracking of one of my orders.
   *
   * @param user current user
   * @param orderId order id
   * @return the delivery and its events
   */
  @GetMapping("/api/v1/orders/{orderId}/tracking")
  @Operation(summary = "Track the delivery of one of my orders")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND (no delivery yet)")
  public ResponseEntity<ApiResponse<DeliveryResponse>> track(
      @CurrentUser AuthenticatedUser user, @PathVariable Long orderId) {
    return ResponseEntity.ok(
        ApiResponse.ok("Order tracking retrieved", deliveryService.trackMine(user.id(), orderId)));
  }
}

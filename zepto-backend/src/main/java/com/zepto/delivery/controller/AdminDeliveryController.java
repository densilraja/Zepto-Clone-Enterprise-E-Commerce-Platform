package com.zepto.delivery.controller;

import com.zepto.common.web.PageResponse;
import com.zepto.delivery.dto.AssignDeliveryRequest;
import com.zepto.delivery.dto.CreateDeliveryPartnerRequest;
import com.zepto.delivery.dto.DeliveryPartnerResponse;
import com.zepto.delivery.dto.DeliveryResponse;
import com.zepto.delivery.service.DeliveryService;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin management of delivery partners and assignments. ADMIN only. */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize(Roles.ADMIN)
@Tag(name = "Admin: delivery", description = "Onboard partners and assign orders. ADMIN only.")
public class AdminDeliveryController {

  private final DeliveryService deliveryService;

  /**
   * Onboards a delivery partner.
   *
   * @param request partner details
   * @return 201 with the partner
   */
  @PostMapping("/delivery-partners")
  @Operation(summary = "Onboard a delivery partner")
  @ApiResponse(responseCode = "201", description = "Created")
  @ApiResponse(responseCode = "409", description = "RESOURCE_ALREADY_EXISTS")
  public ResponseEntity<DeliveryPartnerResponse> createPartner(
      @Valid @RequestBody CreateDeliveryPartnerRequest request) {
    DeliveryPartnerResponse partner = deliveryService.createPartner(request);
    return ResponseEntity.created(URI.create("/api/v1/admin/delivery-partners/" + partner.id()))
        .body(partner);
  }

  /**
   * Lists delivery partners.
   *
   * @param available optional availability filter
   * @param pageable page request
   * @return one page of partners
   */
  @GetMapping("/delivery-partners")
  @Operation(summary = "List delivery partners")
  public PageResponse<DeliveryPartnerResponse> listPartners(
      @RequestParam(required = false) Boolean available, @ParameterObject Pageable pageable) {
    return deliveryService.listPartners(available, pageable);
  }

  /**
   * Assigns a packed order to a partner.
   *
   * @param request order and partner
   * @return 201 with the delivery
   */
  @PostMapping("/deliveries")
  @Operation(summary = "Assign a packed order to an available partner")
  @ApiResponse(responseCode = "201", description = "Assigned")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
  @ApiResponse(responseCode = "409", description = "RESOURCE_ALREADY_EXISTS")
  @ApiResponse(
      responseCode = "422",
      description = "INVALID_STATE_TRANSITION or BUSINESS_RULE_VIOLATION (partner busy)")
  public ResponseEntity<DeliveryResponse> assign(
      @Valid @RequestBody AssignDeliveryRequest request) {
    DeliveryResponse delivery = deliveryService.assign(request);
    return ResponseEntity.created(
            URI.create("/api/v1/admin/deliveries/orders/" + delivery.orderId()))
        .body(delivery);
  }

  /**
   * Returns the delivery of an order.
   *
   * @param orderId order id
   * @return the delivery
   */
  @GetMapping("/deliveries/orders/{orderId}")
  @Operation(summary = "Get the delivery of an order")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
  public DeliveryResponse getByOrder(@PathVariable Long orderId) {
    return deliveryService.getByOrder(orderId);
  }
}

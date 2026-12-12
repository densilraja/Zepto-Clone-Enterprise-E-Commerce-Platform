package com.zepto.delivery.controller;

import com.zepto.common.web.PageResponse;
import com.zepto.delivery.dto.DeliveryResponse;
import com.zepto.delivery.dto.UpdateDeliveryStatusRequest;
import com.zepto.delivery.service.DeliveryService;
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
import org.springframework.web.bind.annotation.RestController;

/** The current delivery partner's deliveries. DELIVERY_PARTNER only. */
@RestController
@RequestMapping("/api/v1/deliveries/me")
@RequiredArgsConstructor
@PreAuthorize(Roles.DELIVERY_PARTNER)
@Tag(name = "My deliveries", description = "Deliveries assigned to me. DELIVERY_PARTNER only.")
public class PartnerDeliveryController {

  private final DeliveryService deliveryService;

  /**
   * Lists my deliveries.
   *
   * @param user current partner
   * @param pageable page request
   * @return one page of deliveries, newest first
   */
  @GetMapping
  @Operation(summary = "List my deliveries")
  public PageResponse<DeliveryResponse> list(
      @CurrentUser AuthenticatedUser user,
      @ParameterObject @PageableDefault(sort = "assignedAt", direction = Sort.Direction.DESC)
          Pageable pageable) {
    return deliveryService.listMine(user.id(), pageable);
  }

  /**
   * Marks one of my deliveries picked up or delivered.
   *
   * @param user current partner
   * @param deliveryId delivery id
   * @param request status and note
   * @return the updated delivery
   */
  @PutMapping("/{deliveryId}/status")
  @Operation(summary = "Mark a delivery picked up or delivered")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND (or another partner's)")
  @ApiResponse(responseCode = "422", description = "INVALID_STATE_TRANSITION")
  public DeliveryResponse updateStatus(
      @CurrentUser AuthenticatedUser user,
      @PathVariable Long deliveryId,
      @Valid @RequestBody UpdateDeliveryStatusRequest request) {
    return deliveryService.updateStatus(user.id(), deliveryId, request);
  }
}

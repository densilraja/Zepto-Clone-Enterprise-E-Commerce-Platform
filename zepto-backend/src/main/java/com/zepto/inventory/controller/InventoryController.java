package com.zepto.inventory.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.common.web.PageResponse;
import com.zepto.inventory.dto.InventoryResponse;
import com.zepto.inventory.dto.InventoryUpdateRequest;
import com.zepto.inventory.entity.InventoryStatus;
import com.zepto.inventory.service.InventoryService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Stock management. VENDOR (own products) or ADMIN. */
@RestController
@RequestMapping("/api/v1/manage/inventory")
@RequiredArgsConstructor
@PreAuthorize(Roles.VENDOR_OR_ADMIN)
@Tag(name = "Inventory", description = "View and set stock. VENDOR (own products) or ADMIN.")
public class InventoryController {

  private final InventoryService inventoryService;

  /**
   * Lists inventory, for example {@code ?status=LOW_STOCK}.
   *
   * @param actor current user
   * @param status optional status filter
   * @param pageable page, size (max 100) and sort
   * @return one page of inventory
   */
  @GetMapping
  @Operation(summary = "List inventory")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of inventory")
  public ResponseEntity<ApiResponse<PageResponse<InventoryResponse>>> list(
      @CurrentUser AuthenticatedUser actor,
      @RequestParam(required = false) InventoryStatus status,
      @ParameterObject @PageableDefault(sort = "id") Pageable pageable) {
    return ResponseEntity.ok(
        ApiResponse.ok("Inventory retrieved", inventoryService.list(actor, status, pageable)));
  }

  /**
   * Returns the inventory of one product.
   *
   * @param actor current user
   * @param productId product id
   * @return the inventory
   */
  @GetMapping("/products/{productId}")
  @Operation(summary = "Get the inventory of a product")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Inventory")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<InventoryResponse>> get(
      @CurrentUser AuthenticatedUser actor, @PathVariable Long productId) {
    return ResponseEntity.ok(
        ApiResponse.ok("Product inventory retrieved", inventoryService.get(actor, productId)));
  }

  /**
   * Sets the stock of a product.
   *
   * @param actor current user
   * @param productId product id
   * @param request new stock
   * @return the updated inventory
   */
  @PutMapping("/products/{productId}")
  @Operation(summary = "Set the stock of a product")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Updated")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "BUSINESS_RULE_VIOLATION (below reserved)")
  public ResponseEntity<ApiResponse<InventoryResponse>> update(
      @CurrentUser AuthenticatedUser actor,
      @PathVariable Long productId,
      @Valid @RequestBody InventoryUpdateRequest request) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Product inventory updated", inventoryService.update(actor, productId, request)));
  }
}

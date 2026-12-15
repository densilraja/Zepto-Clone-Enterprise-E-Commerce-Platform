package com.zepto.vendor.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.common.web.PageResponse;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import com.zepto.vendor.dto.VendorDecisionRequest;
import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.service.AdminVendorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Vendor review and moderation. ADMIN only. */
@RestController
@RequestMapping("/api/v1/admin/vendors")
@RequiredArgsConstructor
@PreAuthorize(Roles.ADMIN)
@Tag(
    name = "Admin: vendors",
    description = "Approve, reject, suspend and delete vendors. ADMIN only.")
public class AdminVendorController {

  private final AdminVendorService adminVendorService;

  /**
   * Lists vendors.
   *
   * @param status optional status filter, for example {@code PENDING}
   * @param pageable page, size (max 100) and sort
   * @return one page of vendors
   */
  @GetMapping
  @Operation(summary = "List vendors")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of vendors")
  public ResponseEntity<ApiResponse<PageResponse<VendorResponse>>> list(
      @RequestParam(required = false) VendorStatus status,
      @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
          Pageable pageable) {
    return ResponseEntity.ok(
        ApiResponse.ok("Vendors fetched successfully", adminVendorService.list(status, pageable)));
  }

  /**
   * Returns one vendor.
   *
   * @param vendorId vendor id
   * @return the vendor
   */
  @GetMapping("/{vendorId}")
  @Operation(summary = "Get a vendor")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Vendor")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<VendorResponse>> get(@PathVariable Long vendorId) {
    return ResponseEntity.ok(
        ApiResponse.ok("Vendor fetched successfully", adminVendorService.get(vendorId)));
  }

  /**
   * Approves a vendor.
   *
   * @param admin acting administrator
   * @param vendorId vendor id
   * @return the approved vendor
   */
  @PostMapping("/{vendorId}/approve")
  @Operation(summary = "Approve a vendor")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Approved")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "INVALID_STATE_TRANSITION")
  public ResponseEntity<ApiResponse<VendorResponse>> approve(
      @CurrentUser AuthenticatedUser admin, @PathVariable Long vendorId) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Vendor approved successfully", adminVendorService.approve(admin.id(), vendorId)));
  }

  /**
   * Rejects a pending vendor with a reason.
   *
   * @param admin acting administrator
   * @param vendorId vendor id
   * @param request reason
   * @return the rejected vendor
   */
  @PostMapping("/{vendorId}/reject")
  @Operation(summary = "Reject a vendor")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Rejected")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED (reason required)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "INVALID_STATE_TRANSITION")
  public ResponseEntity<ApiResponse<VendorResponse>> reject(
      @CurrentUser AuthenticatedUser admin,
      @PathVariable Long vendorId,
      @Valid @RequestBody VendorDecisionRequest request) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Vendor rejected successfully",
            adminVendorService.reject(admin.id(), vendorId, request.reason())));
  }

  /**
   * Suspends an approved vendor with a reason.
   *
   * @param admin acting administrator
   * @param vendorId vendor id
   * @param request reason
   * @return the suspended vendor
   */
  @PostMapping("/{vendorId}/suspend")
  @Operation(summary = "Suspend a vendor")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Suspended")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "INVALID_STATE_TRANSITION")
  public ResponseEntity<ApiResponse<VendorResponse>> suspend(
      @CurrentUser AuthenticatedUser admin,
      @PathVariable Long vendorId,
      @Valid @RequestBody VendorDecisionRequest request) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Vendor suspended successfully",
            adminVendorService.suspend(admin.id(), vendorId, request.reason())));
  }

  /**
   * Soft-deletes a vendor.
   *
   * @param admin acting administrator
   * @param vendorId vendor id
   * @return 200
   */
  @DeleteMapping("/{vendorId}")
  @Operation(summary = "Delete a vendor (soft delete)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Deleted")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<Void>> delete(
      @CurrentUser AuthenticatedUser admin, @PathVariable Long vendorId) {
    adminVendorService.delete(admin.id(), vendorId);
    return ResponseEntity.ok(ApiResponse.ok("Vendor deleted successfully"));
  }
}

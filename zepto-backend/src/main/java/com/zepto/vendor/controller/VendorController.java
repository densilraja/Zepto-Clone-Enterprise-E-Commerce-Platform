package com.zepto.vendor.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import com.zepto.vendor.dto.VendorRegisterRequest;
import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.service.VendorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Vendor registration (public) and the vendor's own profile (VENDOR). */
@RestController
@RequestMapping("/api/v1/vendors")
@RequiredArgsConstructor
@Tag(name = "Vendors", description = "Vendor registration (public) and own profile (VENDOR)")
public class VendorController {

  private final VendorService vendorService;

  /**
   * Registers a vendor; the vendor can log in once an administrator approves it.
   *
   * @param request registration data
   * @return 201 with the pending vendor
   */
  @PostMapping("/register")
  @SecurityRequirements
  @Operation(summary = "Register as a vendor (pending admin approval)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Registered, pending approval")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "RESOURCE_ALREADY_EXISTS")
  public ResponseEntity<ApiResponse<VendorResponse>> register(
      @Valid @RequestBody VendorRegisterRequest request) {
    VendorResponse response = vendorService.register(request);
    return ResponseEntity.created(URI.create("/api/v1/vendors/me"))
        .body(ApiResponse.ok("Vendor registered successfully", response));
  }

  /**
   * Returns the current vendor's shop profile.
   *
   * @param user current user
   * @return the vendor
   */
  @GetMapping("/me")
  @PreAuthorize(Roles.VENDOR)
  @Operation(summary = "Get my vendor profile")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Vendor profile")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "ACCESS_DENIED")
  public ResponseEntity<ApiResponse<VendorResponse>> getMine(@CurrentUser AuthenticatedUser user) {
    return ResponseEntity.ok(
        ApiResponse.ok("Vendor profile fetched successfully", vendorService.getMine(user.id())));
  }
}

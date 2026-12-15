package com.zepto.user.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.common.web.PageResponse;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import com.zepto.user.dto.UserResponse;
import com.zepto.user.dto.UserStatusRequest;
import com.zepto.user.entity.UserRole;
import com.zepto.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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

/** Account administration. ADMIN only. */
@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@PreAuthorize(Roles.ADMIN)
@Tag(name = "Admin: users", description = "List, view, enable and disable accounts. ADMIN only.")
public class AdminUserController {

  private final UserService userService;

  /**
   * Lists accounts.
   *
   * @param role optional role filter
   * @param q optional name or email fragment
   * @param pageable page, size (max 100) and sort
   * @return one page of accounts
   */
  @GetMapping
  @Operation(summary = "Search accounts")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of accounts")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "ACCESS_DENIED")
  public ResponseEntity<ApiResponse<PageResponse<UserResponse>>> search(
      @Parameter(description = "Role filter") @RequestParam(required = false) UserRole role,
      @Parameter(description = "Name or email fragment") @RequestParam(required = false) String q,
      @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
          Pageable pageable) {
    return ResponseEntity.ok(
        ApiResponse.ok("Users fetched successfully", userService.search(role, q, pageable)));
  }

  /**
   * Returns one account.
   *
   * @param userId account id
   * @return the account
   */
  @GetMapping("/{userId}")
  @Operation(summary = "Get an account")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Account")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<UserResponse>> get(@PathVariable Long userId) {
    return ResponseEntity.ok(
        ApiResponse.ok("User fetched successfully", userService.getById(userId)));
  }

  /**
   * Enables or disables an account.
   *
   * @param admin acting administrator
   * @param userId account id
   * @param request new state
   * @return the updated account
   */
  @PutMapping("/{userId}/status")
  @Operation(summary = "Enable or disable an account")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Updated")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "BUSINESS_RULE_VIOLATION (self-disable)")
  public ResponseEntity<ApiResponse<UserResponse>> setStatus(
      @CurrentUser AuthenticatedUser admin,
      @PathVariable Long userId,
      @Valid @RequestBody UserStatusRequest request) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            "User status updated successfully",
            userService.setEnabled(admin.id(), userId, request.enabled())));
  }
}

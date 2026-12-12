package com.zepto.user.controller;

import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import com.zepto.user.dto.ChangePasswordRequest;
import com.zepto.user.dto.UpdateProfileRequest;
import com.zepto.user.dto.UserResponse;
import com.zepto.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The current user's own profile. Available to every role. */
@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
@PreAuthorize(Roles.AUTHENTICATED)
@Tag(name = "Profile", description = "The current user's profile. Any authenticated role.")
public class UserController {

  private final UserService userService;

  /**
   * Returns the current user's profile.
   *
   * @param user current user
   * @return the profile
   */
  @GetMapping
  @Operation(summary = "Get my profile")
  @ApiResponse(responseCode = "200", description = "Profile")
  @ApiResponse(responseCode = "401", description = "UNAUTHORIZED")
  public UserResponse getProfile(@CurrentUser AuthenticatedUser user) {
    return userService.getProfile(user.id());
  }

  /**
   * Updates the current user's name and phone.
   *
   * @param user current user
   * @param request new values
   * @return the updated profile
   */
  @PutMapping
  @Operation(summary = "Update my profile")
  @ApiResponse(responseCode = "200", description = "Updated")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "409", description = "RESOURCE_ALREADY_EXISTS (phone)")
  public UserResponse updateProfile(
      @CurrentUser AuthenticatedUser user, @Valid @RequestBody UpdateProfileRequest request) {
    return userService.updateProfile(user.id(), request);
  }

  /**
   * Changes the current user's password and logs out other sessions.
   *
   * @param user current user
   * @param request current and new password
   * @return 204
   */
  @PutMapping("/password")
  @Operation(summary = "Change my password")
  @ApiResponse(responseCode = "204", description = "Changed")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS (current password)")
  public ResponseEntity<Void> changePassword(
      @CurrentUser AuthenticatedUser user, @Valid @RequestBody ChangePasswordRequest request) {
    userService.changePassword(user.id(), request);
    return ResponseEntity.noContent().build();
  }
}

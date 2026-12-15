package com.zepto.auth.controller;

import com.zepto.auth.dto.AuthResponse;
import com.zepto.auth.dto.ForgotPasswordRequest;
import com.zepto.auth.dto.LoginRequest;
import com.zepto.auth.dto.RegisterRequest;
import com.zepto.auth.dto.ResetPasswordRequest;
import com.zepto.auth.service.AuthResult;
import com.zepto.auth.service.AuthService;
import com.zepto.auth.service.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public authentication endpoints. Rate-limited per client (see {@code app.rate-limit.rules}). The
 * refresh token travels only in an {@code HttpOnly} cookie.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(name = "Authentication", description = "Register, login, refresh and logout. Public.")
public class AuthController {

  private final AuthService authService;
  private final PasswordResetService passwordResetService;
  private final RefreshCookieFactory cookies;

  /**
   * Registers a customer.
   *
   * @param request registration data
   * @return 201 with the access token and the refresh cookie
   */
  @PostMapping("/register")
  @Operation(summary = "Register a customer account")
  @ApiResponse(responseCode = "201", description = "Registered and logged in")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "409", description = "RESOURCE_ALREADY_EXISTS")
  @ApiResponse(responseCode = "429", description = "RATE_LIMITED")
  public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
    AuthResult result = authService.register(request);
    return ResponseEntity.created(URI.create("/api/v1/users/me"))
        .header(HttpHeaders.SET_COOKIE, cookies.create(result.refreshToken()).toString())
        .body(result.response());
  }

  /**
   * Logs in with email and password.
   *
   * @param request credentials
   * @return 200 with the access token and the refresh cookie
   */
  @PostMapping("/login")
  @Operation(summary = "Log in with email and password")
  @ApiResponse(responseCode = "200", description = "Logged in")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS")
  @ApiResponse(responseCode = "403", description = "ACCOUNT_DISABLED or VENDOR_NOT_APPROVED")
  @ApiResponse(responseCode = "423", description = "ACCOUNT_LOCKED")
  @ApiResponse(responseCode = "429", description = "RATE_LIMITED")
  public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
    return withCookie(HttpStatus.OK, authService.login(request));
  }

  /**
   * Rotates the refresh token and issues a new access token.
   *
   * @param refreshToken value of the refresh cookie
   * @return 200 with a new access token and a new refresh cookie
   */
  @PostMapping("/refresh")
  @Operation(summary = "Get a new access token using the refresh cookie")
  @ApiResponse(responseCode = "200", description = "Tokens rotated")
  @ApiResponse(responseCode = "401", description = "INVALID_REFRESH_TOKEN")
  public ResponseEntity<AuthResponse> refresh(
      @Parameter(in = ParameterIn.COOKIE, name = "zepto_refresh", hidden = true)
          @CookieValue(name = "${app.auth.refresh-cookie-name}", required = false)
          String refreshToken) {
    return withCookie(HttpStatus.OK, authService.refresh(refreshToken));
  }

  /**
   * Revokes the refresh token and clears the cookie.
   *
   * @param refreshToken value of the refresh cookie
   * @return 204
   */
  @PostMapping("/logout")
  @Operation(summary = "Log out and revoke the refresh token")
  @ApiResponse(responseCode = "204", description = "Logged out")
  public ResponseEntity<Void> logout(
      @CookieValue(name = "${app.auth.refresh-cookie-name}", required = false)
          String refreshToken) {
    authService.logout(refreshToken);
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, cookies.clear().toString())
        .build();
  }

  /**
   * Requests a 6-digit password-reset verification code by email.
   *
   * @param request email address
   * @return 204 regardless of whether the email is registered
   */
  @PostMapping("/forgot-password")
  @Operation(summary = "Request an email OTP to reset a forgotten password")
  @ApiResponse(responseCode = "204", description = "OTP dispatched if account exists")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "429", description = "RATE_LIMITED")
  public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
    passwordResetService.requestOtp(request.email());
    return ResponseEntity.noContent().build();
  }

  /**
   * Verifies an email OTP and resets the account password.
   *
   * @param request email, 6-digit OTP and new password
   * @return 204 when the password has been updated
   */
  @PostMapping("/reset-password")
  @Operation(summary = "Verify email OTP and set a new password")
  @ApiResponse(responseCode = "204", description = "Password updated")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS")
  @ApiResponse(responseCode = "429", description = "RATE_LIMITED")
  public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
    passwordResetService.resetPassword(request);
    return ResponseEntity.noContent().build();
  }

  /**
   * Builds a response that sets the refresh cookie.
   *
   * @param status HTTP status
   * @param result authentication result
   * @return the response
   */
  private ResponseEntity<AuthResponse> withCookie(HttpStatus status, AuthResult result) {
    return ResponseEntity.status(status)
        .header(HttpHeaders.SET_COOKIE, cookies.create(result.refreshToken()).toString())
        .body(result.response());
  }
}

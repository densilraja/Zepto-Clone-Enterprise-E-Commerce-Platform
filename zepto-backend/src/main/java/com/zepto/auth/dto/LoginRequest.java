package com.zepto.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Login with email and password.
 *
 * @param email login email
 * @param password password
 */
@Schema(description = "Login credentials")
public record LoginRequest(
    @Schema(example = "asha@example.com") @NotBlank @Email @Size(max = 254) String email,
    @Schema(example = "Str0ng!Pass", format = "password") @NotBlank @Size(max = 72)
        String password) {

  /**
   * Hides the password.
   *
   * @return a representation without the password
   */
  @Override
  public String toString() {
    return "LoginRequest[email=***]";
  }
}

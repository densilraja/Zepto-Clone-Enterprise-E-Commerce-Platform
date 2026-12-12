package com.zepto.auth.dto;

import com.zepto.common.validation.ValidationPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Customer self-registration.
 *
 * @param firstName given name
 * @param lastName family name
 * @param email login email
 * @param phone 10-digit Indian mobile number
 * @param password password satisfying the password policy
 */
@Schema(description = "Customer registration")
public record RegisterRequest(
    @Schema(example = "Asha") @NotBlank @Size(max = 50) String firstName,
    @Schema(example = "Verma") @NotBlank @Size(max = 50) String lastName,
    @Schema(example = "asha@example.com") @NotBlank @Email @Size(max = 254) String email,
    @Schema(example = "9876543210")
        @NotBlank
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE)
        String phone,
    @Schema(example = "Str0ng!Pass", format = "password")
        @NotBlank
        @Pattern(
            regexp = ValidationPatterns.PASSWORD,
            message = ValidationPatterns.PASSWORD_MESSAGE)
        String password) {

  /**
   * Hides the password.
   *
   * @return a representation without the password
   */
  @Override
  public String toString() {
    return "RegisterRequest[firstName=" + firstName + ", lastName=" + lastName + "]";
  }
}

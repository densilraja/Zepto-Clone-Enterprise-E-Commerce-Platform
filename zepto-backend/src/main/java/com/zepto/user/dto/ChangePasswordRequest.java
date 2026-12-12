package com.zepto.user.dto;

import com.zepto.common.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Password change; requires the current password.
 *
 * @param currentPassword current password
 * @param newPassword new password satisfying the password policy
 */
public record ChangePasswordRequest(
    @NotBlank @Size(max = 72) String currentPassword,
    @NotBlank
        @Pattern(
            regexp = ValidationPatterns.PASSWORD,
            message = ValidationPatterns.PASSWORD_MESSAGE)
        String newPassword) {

  /**
   * Hides both passwords.
   *
   * @return a representation without secrets
   */
  @Override
  public String toString() {
    return "ChangePasswordRequest[****]";
  }
}

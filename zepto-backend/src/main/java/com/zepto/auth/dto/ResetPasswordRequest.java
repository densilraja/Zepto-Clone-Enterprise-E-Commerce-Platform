package com.zepto.auth.dto;

import com.zepto.common.validation.ValidationPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request to verify an email OTP and set a new password.
 *
 * @param email registered email address
 * @param otp 6-digit verification code sent by email
 * @param newPassword new password meeting strength rules
 */
public record ResetPasswordRequest(
    @Schema(example = "asha@example.com") @NotBlank @Email @Size(max = 150) String email,
    @Schema(example = "482910")
        @NotBlank
        @Pattern(regexp = "^\\d{6}$", message = "must be a 6-digit code")
        String otp,
    @Schema(example = "NewSecret@123")
        @NotBlank
        @Pattern(
            regexp = ValidationPatterns.PASSWORD,
            message = ValidationPatterns.PASSWORD_MESSAGE)
        String newPassword) {}

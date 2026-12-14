package com.zepto.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request to send a password-reset OTP to an account's email address.
 *
 * @param email registered email address
 */
public record ForgotPasswordRequest(
    @Schema(example = "asha@example.com") @NotBlank @Email @Size(max = 150) String email) {}

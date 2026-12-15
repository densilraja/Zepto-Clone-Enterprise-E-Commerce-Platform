package com.zepto.auth.event;

/**
 * Domain event published when a password-reset OTP has been generated for an account.
 *
 * @param email recipient email address
 * @param firstName recipient first name
 * @param otp 6-digit verification code
 * @param validMinutes validity window in minutes
 */
public record PasswordResetOtpEvent(String email, String firstName, String otp, int validMinutes) {}

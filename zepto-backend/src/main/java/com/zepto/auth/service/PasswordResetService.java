package com.zepto.auth.service;

import com.zepto.auth.dto.ResetPasswordRequest;

/** Self-service password reset verified by an emailed one-time code. */
public interface PasswordResetService {

  /**
   * Issues a 6-digit OTP and emails it if the account exists and is enabled. Unknown or disabled
   * accounts are silently ignored so the endpoint does not reveal registered emails.
   *
   * @param email account email
   */
  void requestOtp(String email);

  /**
   * Verifies the emailed OTP, updates the account password and revokes all active refresh tokens.
   *
   * @param request email, 6-digit OTP and new password
   * @throws com.zepto.common.exception.InvalidCredentialsException if the OTP is invalid or expired
   */
  void resetPassword(ResetPasswordRequest request);
}

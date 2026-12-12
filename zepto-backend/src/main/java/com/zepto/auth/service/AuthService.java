package com.zepto.auth.service;

import com.zepto.auth.dto.LoginRequest;
import com.zepto.auth.dto.RegisterRequest;

/** Customer registration and the token lifecycle. */
public interface AuthService {

  /**
   * Registers a customer account and logs it in.
   *
   * @param request validated registration data
   * @return access token, refresh token and user
   * @throws com.zepto.common.exception.ResourceAlreadyExistsException if the email or phone is
   *     already registered (checked before the password is hashed)
   */
  AuthResult register(RegisterRequest request);

  /**
   * Authenticates with email and password.
   *
   * @param request credentials
   * @return access token, refresh token and user
   * @throws com.zepto.common.exception.InvalidCredentialsException if the email is unknown or the
   *     password is wrong (same message in both cases)
   * @throws com.zepto.common.exception.AccountLockedException if the account is locked
   * @throws com.zepto.common.exception.BusinessException with {@code ACCOUNT_DISABLED} or {@code
   *     VENDOR_NOT_APPROVED} if the account may not log in
   */
  AuthResult login(LoginRequest request);

  /**
   * Exchanges a refresh token for a new access token and a new refresh token.
   *
   * @param refreshToken raw refresh token from the cookie
   * @return new tokens and the user
   * @throws com.zepto.common.exception.InvalidTokenException if the token is unknown, expired,
   *     revoked or reused
   */
  AuthResult refresh(String refreshToken);

  /**
   * Revokes a refresh token. Unknown tokens are ignored so logout is idempotent.
   *
   * @param refreshToken raw refresh token, may be {@code null}
   */
  void logout(String refreshToken);
}

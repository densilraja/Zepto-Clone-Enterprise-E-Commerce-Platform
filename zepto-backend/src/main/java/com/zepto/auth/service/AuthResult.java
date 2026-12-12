package com.zepto.auth.service;

import com.zepto.auth.dto.AuthResponse;

/**
 * Internal result of an authentication operation: the response body plus the raw refresh token that
 * the controller puts into a cookie. Never serialised.
 *
 * @param response body returned to the client
 * @param refreshToken raw refresh token
 */
public record AuthResult(AuthResponse response, String refreshToken) {

  /**
   * Hides the refresh token.
   *
   * @return a representation without the token
   */
  @Override
  public String toString() {
    return "AuthResult[user=" + response.user().id() + "]";
  }
}

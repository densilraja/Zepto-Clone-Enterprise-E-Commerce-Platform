package com.zepto.auth.controller;

import com.zepto.auth.service.AuthProperties;
import com.zepto.security.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Builds the refresh-token cookie: {@code HttpOnly} (not readable by scripts), {@code Secure}
 * (HTTPS only, except on local HTTP), {@code SameSite=Strict} and scoped to the auth path.
 */
@Component
@RequiredArgsConstructor
public class RefreshCookieFactory {

  private final AuthProperties authProperties;
  private final JwtProperties jwtProperties;

  /**
   * Creates the cookie carrying a refresh token.
   *
   * @param refreshToken raw refresh token
   * @return the cookie
   */
  public ResponseCookie create(String refreshToken) {
    return base(refreshToken).maxAge(jwtProperties.refreshTokenTtl()).build();
  }

  /**
   * Creates a cookie that deletes the refresh token in the browser.
   *
   * @return the expiring cookie
   */
  public ResponseCookie clear() {
    return base("").maxAge(0).build();
  }

  /**
   * Returns the name of the cookie.
   *
   * @return the cookie name
   */
  public String cookieName() {
    return authProperties.refreshCookieName();
  }

  /**
   * Creates a builder with the common attributes.
   *
   * @param value cookie value
   * @return the builder
   */
  private ResponseCookie.ResponseCookieBuilder base(String value) {
    return ResponseCookie.from(authProperties.refreshCookieName(), value)
        .httpOnly(true)
        .secure(authProperties.refreshCookieSecure())
        .sameSite("Strict")
        .path(authProperties.refreshCookiePath());
  }
}

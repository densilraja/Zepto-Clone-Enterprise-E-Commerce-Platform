package com.zepto.auth.service;

import com.zepto.user.entity.User;

/** Issues, rotates and revokes refresh tokens. */
public interface RefreshTokenService {

  /**
   * Issues a refresh token in a new family (a new login).
   *
   * @param user owner
   * @return the raw token, to be sent to the client once
   */
  String issue(User user);

  /**
   * Validates and rotates a refresh token.
   *
   * @param rawToken token presented by the client
   * @return the owner and the replacement token
   * @throws com.zepto.common.exception.InvalidTokenException if the token cannot be used
   */
  Rotation rotate(String rawToken);

  /**
   * Revokes a token if it exists.
   *
   * @param rawToken token presented by the client
   */
  void revoke(String rawToken);

  /**
   * Revokes every token of a user.
   *
   * @param userId owner
   */
  void revokeAll(Long userId);

  /**
   * Result of a rotation.
   *
   * @param user owner of the token
   * @param newToken raw replacement token
   */
  record Rotation(User user, String newToken) {

    /**
     * Hides the token.
     *
     * @return a representation without the token
     */
    @Override
    public String toString() {
      return "Rotation[user=" + user.getId() + "]";
    }
  }
}

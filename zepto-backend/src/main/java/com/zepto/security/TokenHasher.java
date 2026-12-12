package com.zepto.security;

import java.security.SecureRandom;
import java.util.Base64;
import org.apache.commons.codec.digest.DigestUtils;

/** Generates opaque random tokens and hashes them for storage. Thread-safe. */
public final class TokenHasher {

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final int TOKEN_BYTES = 32;

  /** Prevents instantiation. */
  private TokenHasher() {}

  /**
   * Generates a URL-safe random token with 256 bits of entropy.
   *
   * @return the token
   */
  public static String newToken() {
    byte[] bytes = new byte[TOKEN_BYTES];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /**
   * Returns the hex-encoded SHA-256 of a token.
   *
   * @param token raw token
   * @return 64-character lower-case hex string
   */
  public static String sha256(String token) {
    return DigestUtils.sha256Hex(token);
  }
}

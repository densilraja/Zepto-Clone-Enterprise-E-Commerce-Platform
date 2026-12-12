package com.zepto.security;

import com.zepto.user.entity.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/**
 * Issues and verifies signed JWT access tokens (HS256).
 *
 * <p>Tokens carry the user id as subject plus {@code email} and {@code role} claims, and are bound
 * to a configured issuer and audience. Verification checks signature, expiry (using the injected
 * {@link Clock}), issuer, audience and the presence of the role claim. Thread-safe.
 */
@Service
public class JwtService {

  /** Minimum key length required by RFC 7518 for HS256. */
  static final int MIN_KEY_BYTES = 32;

  static final String CLAIM_EMAIL = "email";
  static final String CLAIM_ROLE = "role";

  private final JwtProperties properties;
  private final Clock clock;
  private final SecretKey key;

  /**
   * Creates the service and validates the signing key.
   *
   * @param properties JWT settings
   * @param clock clock used for issue and expiry times
   * @throws IllegalStateException if the secret is not Base64 or shorter than 256 bits
   */
  public JwtService(JwtProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
    this.key = buildKey(properties.secret());
  }

  /**
   * Issues an access token for a user.
   *
   * @param userId user id, stored as subject
   * @param email login email
   * @param role account role
   * @return the compact signed token
   */
  public String generateAccessToken(Long userId, String email, UserRole role) {
    Instant now = clock.instant();
    return Jwts.builder()
        .id(UUID.randomUUID().toString())
        .subject(String.valueOf(userId))
        .issuer(properties.issuer())
        .audience()
        .add(properties.audience())
        .and()
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plus(properties.accessTokenTtl())))
        .claim(CLAIM_EMAIL, email)
        .claim(CLAIM_ROLE, role.name())
        .signWith(key, Jwts.SIG.HS256)
        .compact();
  }

  /**
   * Verifies a token and converts its claims into the authenticated principal.
   *
   * @param token compact JWT from the {@code Authorization} header
   * @return the authenticated user
   * @throws JwtException if the token is malformed, expired, wrongly signed, has the wrong issuer
   *     or audience, or misses a required claim
   */
  public AuthenticatedUser parseAccessToken(String token) {
    Claims claims =
        Jwts.parser()
            .verifyWith(key)
            .requireIssuer(properties.issuer())
            .requireAudience(properties.audience())
            .clock(() -> Date.from(clock.instant()))
            .build()
            .parseSignedClaims(token)
            .getPayload();
    String role = claims.get(CLAIM_ROLE, String.class);
    String email = claims.get(CLAIM_EMAIL, String.class);
    if (role == null || email == null || claims.getSubject() == null) {
      throw new MissingClaimException("Token is missing a required claim");
    }
    try {
      return new AuthenticatedUser(
          Long.valueOf(claims.getSubject()), email, UserRole.valueOf(role));
    } catch (IllegalArgumentException ex) {
      throw new MissingClaimException("Token has an invalid subject or role", ex);
    }
  }

  /**
   * Returns the configured access-token lifetime in seconds, for the {@code expiresIn} field.
   *
   * @return lifetime in seconds
   */
  public long accessTokenTtlSeconds() {
    return properties.accessTokenTtl().toSeconds();
  }

  /**
   * Decodes and checks the Base64 signing key.
   *
   * @param secret Base64-encoded key
   * @return the HMAC key
   */
  private static SecretKey buildKey(String secret) {
    byte[] bytes;
    try {
      bytes = Base64.getDecoder().decode(secret.trim());
    } catch (IllegalArgumentException | DecodingException ex) {
      throw new IllegalStateException("JWT_SECRET must be Base64 encoded", ex);
    }
    if (bytes.length < MIN_KEY_BYTES) {
      throw new IllegalStateException(
          "JWT_SECRET must decode to at least 256 bits; generate one with: openssl rand -base64 48");
    }
    return Keys.hmacShaKeyFor(bytes);
  }

  /** Raised when a correctly signed token lacks a claim this application needs. */
  static final class MissingClaimException extends JwtException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message what is missing
     */
    MissingClaimException(String message) {
      super(message);
    }

    /**
     * Creates the exception with its cause.
     *
     * @param message detail message
     * @param cause the underlying parsing failure
     */
    MissingClaimException(String message, Throwable cause) {
      super(message, cause);
    }
  }
}

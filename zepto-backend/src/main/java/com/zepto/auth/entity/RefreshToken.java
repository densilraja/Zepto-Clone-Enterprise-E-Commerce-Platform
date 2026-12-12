package com.zepto.auth.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A refresh token (table {@code refresh_tokens}).
 *
 * <p>Only the SHA-256 hash of the token is stored, so a database leak does not reveal usable
 * tokens. Tokens are single-use: refreshing revokes the presented token and issues a new one in the
 * same {@code familyId}. Presenting an already revoked token is treated as theft and revokes the
 * whole family (ADR 0005).
 */
@Getter
@Entity
@Table(name = "refresh_tokens")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private User user;

  /** Hex-encoded SHA-256 of the raw token. */
  @Column(name = "token_hash", nullable = false, unique = true, length = 64)
  private String tokenHash;

  /** Groups all tokens descending from one login. */
  @Column(name = "family_id", nullable = false, length = 36)
  private String familyId;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  /** When the token was used or revoked; {@code null} while usable. */
  @Column(name = "revoked_at")
  private Instant revokedAt;

  /**
   * Creates a usable token.
   *
   * @param user owner
   * @param tokenHash SHA-256 of the raw token
   * @param familyId login family
   * @param expiresAt expiry instant
   */
  public RefreshToken(User user, String tokenHash, String familyId, Instant expiresAt) {
    this.user = user;
    this.tokenHash = tokenHash;
    this.familyId = familyId;
    this.expiresAt = expiresAt;
  }

  /**
   * Tells whether the token is revoked.
   *
   * @return {@code true} once revoked
   */
  public boolean isRevoked() {
    return revokedAt != null;
  }

  /**
   * Tells whether the token is expired.
   *
   * @param now current time
   * @return {@code true} if expired
   */
  public boolean isExpiredAt(Instant now) {
    return !expiresAt.isAfter(now);
  }

  /**
   * Revokes the token if it is not revoked yet.
   *
   * @param now current time
   */
  public void revoke(Instant now) {
    if (revokedAt == null) {
      revokedAt = now;
    }
  }
}

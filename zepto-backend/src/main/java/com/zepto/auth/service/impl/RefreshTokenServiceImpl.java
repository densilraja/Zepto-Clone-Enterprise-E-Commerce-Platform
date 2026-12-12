package com.zepto.auth.service.impl;

import com.zepto.auth.entity.RefreshToken;
import com.zepto.auth.repository.RefreshTokenRepository;
import com.zepto.auth.service.RefreshTokenService;
import com.zepto.common.exception.InvalidTokenException;
import com.zepto.security.JwtProperties;
import com.zepto.security.TokenHasher;
import com.zepto.user.entity.User;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Database-backed refresh tokens with rotation and reuse detection (ADR 0005).
 *
 * <p>Rotation and the reuse response run in their own transaction ({@code REQUIRES_NEW} for the
 * family revocation) so that revoking a stolen family is committed even though the caller then
 * fails with 401.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenServiceImpl implements RefreshTokenService {

  static final String INVALID_MESSAGE = "Refresh token is invalid or expired";

  private final RefreshTokenRepository repository;
  private final JwtProperties jwtProperties;
  private final Clock clock;
  private final FamilyRevoker familyRevoker;

  /** {@inheritDoc} */
  @Override
  @Transactional
  public String issue(User user) {
    return issueInFamily(user, UUID.randomUUID().toString());
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(noRollbackFor = InvalidTokenException.class)
  public Rotation rotate(String rawToken) {
    if (rawToken == null || rawToken.isBlank()) {
      throw new InvalidTokenException(INVALID_MESSAGE);
    }
    Instant now = clock.instant();
    RefreshToken token =
        repository
            .findByTokenHash(TokenHasher.sha256(rawToken))
            .orElseThrow(() -> new InvalidTokenException(INVALID_MESSAGE));
    if (token.isRevoked()) {
      log.warn(
          "Refresh token reuse detected for user {}; revoking family", token.getUser().getId());
      familyRevoker.revokeFamily(token.getFamilyId(), now);
      throw new InvalidTokenException(INVALID_MESSAGE);
    }
    if (token.isExpiredAt(now)) {
      throw new InvalidTokenException(INVALID_MESSAGE);
    }
    token.revoke(now);
    User user = token.getUser();
    return new Rotation(user, issueInFamily(user, token.getFamilyId()));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void revoke(String rawToken) {
    if (rawToken == null || rawToken.isBlank()) {
      return;
    }
    repository
        .findByTokenHash(TokenHasher.sha256(rawToken))
        .ifPresent(t -> repository.revokeFamily(t.getFamilyId(), clock.instant()));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void revokeAll(Long userId) {
    int revoked = repository.revokeAllForUser(userId, clock.instant());
    log.info("Revoked {} refresh token(s) of user {}", revoked, userId);
  }

  /** Deletes tokens that expired more than a day ago; runs hourly. */
  @Scheduled(cron = "${app.auth.cleanup-cron:0 17 * * * *}")
  @Transactional
  public void purgeExpired() {
    int deleted = repository.deleteExpiredBefore(clock.instant().minusSeconds(86_400));
    log.debug("Purged {} expired refresh token(s)", deleted);
  }

  /**
   * Stores a new token in a family.
   *
   * @param user owner
   * @param familyId login family
   * @return the raw token
   */
  private String issueInFamily(User user, String familyId) {
    String raw = TokenHasher.newToken();
    Instant expiresAt = clock.instant().plus(jwtProperties.refreshTokenTtl());
    repository.save(new RefreshToken(user, TokenHasher.sha256(raw), familyId, expiresAt));
    return raw;
  }

  /** Revokes a token family in a separate transaction so that it survives the caller's error. */
  @Service
  @RequiredArgsConstructor
  public static class FamilyRevoker {

    private final RefreshTokenRepository repository;

    /**
     * Revokes every usable token of a family.
     *
     * @param familyId login family
     * @param now revocation time
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeFamily(String familyId, Instant now) {
      repository.revokeFamily(familyId, now);
    }
  }
}

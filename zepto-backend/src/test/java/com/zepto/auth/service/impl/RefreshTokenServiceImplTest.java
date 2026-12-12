package com.zepto.auth.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.zepto.auth.entity.RefreshToken;
import com.zepto.auth.repository.RefreshTokenRepository;
import com.zepto.auth.service.RefreshTokenService.Rotation;
import com.zepto.common.exception.InvalidTokenException;
import com.zepto.security.JwtProperties;
import com.zepto.security.TokenHasher;
import com.zepto.support.Entities;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link RefreshTokenServiceImpl}: issuing, rotation, reuse detection and
 * revocation.
 */
@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");

  @Mock private RefreshTokenRepository repository;
  @Mock private RefreshTokenServiceImpl.FamilyRevoker familyRevoker;

  private RefreshTokenServiceImpl service;
  private User user;

  @BeforeEach
  void setUp() {
    JwtProperties props =
        new JwtProperties("x", "iss", "aud", Duration.ofMinutes(15), Duration.ofDays(7));
    service =
        new RefreshTokenServiceImpl(
            repository, props, Clock.fixed(NOW, ZoneOffset.UTC), familyRevoker);
    user =
        Entities.withId(
            User.builder()
                .firstName("A")
                .lastName("B")
                .email("a@example.com")
                .phone("9876543210")
                .passwordHash("h")
                .role(UserRole.USER)
                .build(),
            1);
  }

  @Test
  void rotateIssuesANewTokenInTheSameFamily() {
    RefreshToken token =
        new RefreshToken(user, TokenHasher.sha256("raw"), "fam", NOW.plusSeconds(60));
    given(repository.findByTokenHash(TokenHasher.sha256("raw"))).willReturn(Optional.of(token));

    Rotation rotation = service.rotate("raw");
    assertThat(rotation.user()).isSameAs(user);
    assertThat(rotation.newToken()).isNotBlank().isNotEqualTo("raw");
    assertThat(token.isRevoked()).isTrue();
    verify(repository).save(any(RefreshToken.class));
  }

  @Test
  void rotateRejectsMissingUnknownExpiredAndReusedTokens() {
    assertThatThrownBy(() -> service.rotate(null)).isInstanceOf(InvalidTokenException.class);
    assertThatThrownBy(() -> service.rotate(" ")).isInstanceOf(InvalidTokenException.class);

    given(repository.findByTokenHash(TokenHasher.sha256("unknown"))).willReturn(Optional.empty());
    assertThatThrownBy(() -> service.rotate("unknown")).isInstanceOf(InvalidTokenException.class);

    RefreshToken expired = new RefreshToken(user, "h1", "fam", NOW.minusSeconds(1));
    given(repository.findByTokenHash(TokenHasher.sha256("expired")))
        .willReturn(Optional.of(expired));
    assertThatThrownBy(() -> service.rotate("expired")).isInstanceOf(InvalidTokenException.class);
    verify(familyRevoker, never()).revokeFamily(any(), any());

    RefreshToken reused = new RefreshToken(user, "h2", "fam-2", NOW.plusSeconds(60));
    reused.revoke(NOW.minusSeconds(5));
    given(repository.findByTokenHash(TokenHasher.sha256("reused"))).willReturn(Optional.of(reused));
    assertThatThrownBy(() -> service.rotate("reused")).isInstanceOf(InvalidTokenException.class);
    verify(familyRevoker).revokeFamily("fam-2", NOW);
  }

  @Test
  void revokeIgnoresBlankTokensAndRevokesTheFamily() {
    service.revoke(null);
    service.revoke("");
    verifyNoInteractions(repository);

    RefreshToken token = new RefreshToken(user, "h", "fam", NOW.plusSeconds(60));
    given(repository.findByTokenHash(TokenHasher.sha256("raw"))).willReturn(Optional.of(token));
    service.revoke("raw");
    verify(repository).revokeFamily("fam", NOW);
  }

  @Test
  void revokeAllAndPurge() {
    given(repository.revokeAllForUser(1L, NOW)).willReturn(2);
    service.revokeAll(1L);
    given(repository.deleteExpiredBefore(NOW.minus(Duration.ofDays(1)))).willReturn(3);
    service.purgeExpired();
    verify(repository).deleteExpiredBefore(NOW.minus(Duration.ofDays(1)));

    new RefreshTokenServiceImpl.FamilyRevoker(repository).revokeFamily("f", NOW);
    verify(repository).revokeFamily("f", NOW);
  }
}

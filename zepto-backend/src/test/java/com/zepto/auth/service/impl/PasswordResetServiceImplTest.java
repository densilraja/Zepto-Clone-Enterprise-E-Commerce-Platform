package com.zepto.auth.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.zepto.auth.dto.ResetPasswordRequest;
import com.zepto.auth.entity.PasswordResetOtp;
import com.zepto.auth.event.PasswordResetOtpEvent;
import com.zepto.auth.repository.PasswordResetOtpRepository;
import com.zepto.auth.service.RefreshTokenService;
import com.zepto.common.exception.InvalidCredentialsException;
import com.zepto.security.TokenHasher;
import com.zepto.support.Entities;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Unit tests for {@link PasswordResetServiceImpl}. */
class PasswordResetServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");

  private final UserRepository userRepository = mock(UserRepository.class);
  private final PasswordResetOtpRepository otpRepository = mock(PasswordResetOtpRepository.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final RefreshTokenService refreshTokenService = mock(RefreshTokenService.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
  private PasswordResetServiceImpl service;

  @BeforeEach
  void setUp() {
    service =
        new PasswordResetServiceImpl(
            userRepository,
            otpRepository,
            passwordEncoder,
            refreshTokenService,
            events,
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  private User activeUser() {
    User user =
        User.builder()
            .firstName("Asha")
            .lastName("Rao")
            .email("asha@example.com")
            .phone("9876543210")
            .passwordHash("old-hash")
            .role(UserRole.USER)
            .build();
    Entities.withId(user, 7L);
    return user;
  }

  @Test
  void requestOtpSavesHashAndPublishesEmailEvent() {
    User user = activeUser();
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(user));

    service.requestOtp("  ASHA@example.com ");

    verify(otpRepository).invalidateAllForUser(7L, NOW);
    ArgumentCaptor<PasswordResetOtp> saved = ArgumentCaptor.forClass(PasswordResetOtp.class);
    verify(otpRepository).save(saved.capture());
    ArgumentCaptor<PasswordResetOtpEvent> event =
        ArgumentCaptor.forClass(PasswordResetOtpEvent.class);
    verify(events).publishEvent(event.capture());

    PasswordResetOtpEvent published = event.getValue();
    assertThat(published.email()).isEqualTo("asha@example.com");
    assertThat(published.otp()).matches("\\d{6}");
    assertThat(saved.getValue().getOtpHash()).isEqualTo(TokenHasher.sha256("7:" + published.otp()));
    assertThat(saved.getValue().getExpiresAt())
        .isEqualTo(NOW.plus(Duration.ofMinutes(PasswordResetServiceImpl.OTP_VALID_MINUTES)));
  }

  @Test
  void requestOtpSilentlyIgnoresUnknownOrDisabledUsers() {
    given(userRepository.findByEmail("nobody@example.com")).willReturn(Optional.empty());
    service.requestOtp("nobody@example.com");
    verify(otpRepository, never()).save(any());
    verify(events, never()).publishEvent(any());

    User disabled = activeUser();
    disabled.setEnabled(false);
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(disabled));
    service.requestOtp("asha@example.com");
    verify(otpRepository, never()).save(any());
  }

  @Test
  void resetPasswordUpdatesHashAndRevokesSessionsWhenOtpMatches() {
    User user = activeUser();
    PasswordResetOtp record =
        new PasswordResetOtp(user, TokenHasher.sha256("7:654321"), NOW.plus(Duration.ofMinutes(5)));
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(user));
    given(otpRepository.findTopByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(7L))
        .willReturn(Optional.of(record));
    given(passwordEncoder.encode("NewSecret@123")).willReturn("new-hash");

    service.resetPassword(new ResetPasswordRequest("asha@example.com", "654321", "NewSecret@123"));

    assertThat(user.getPassword()).isEqualTo("new-hash");
    assertThat(record.getUsedAt()).isEqualTo(NOW);
    verify(refreshTokenService).revokeAll(7L);
  }

  @Test
  void resetPasswordRejectsUnknownExpiredAndWrongOtps() {
    given(userRepository.findByEmail("nobody@example.com")).willReturn(Optional.empty());
    assertThatThrownBy(
            () ->
                service.resetPassword(
                    new ResetPasswordRequest("nobody@example.com", "123456", "NewSecret@123")))
        .isInstanceOf(InvalidCredentialsException.class);

    User user = activeUser();
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(user));

    PasswordResetOtp expired =
        new PasswordResetOtp(
            user, TokenHasher.sha256("7:123456"), NOW.minus(Duration.ofMinutes(1)));
    given(otpRepository.findTopByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(7L))
        .willReturn(Optional.of(expired));
    assertThatThrownBy(
            () ->
                service.resetPassword(
                    new ResetPasswordRequest("asha@example.com", "123456", "NewSecret@123")))
        .isInstanceOf(InvalidCredentialsException.class);
    assertThat(expired.getUsedAt()).isEqualTo(NOW);

    PasswordResetOtp active =
        new PasswordResetOtp(user, TokenHasher.sha256("7:654321"), NOW.plus(Duration.ofMinutes(5)));
    given(otpRepository.findTopByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(7L))
        .willReturn(Optional.of(active));
    for (int i = 0; i < PasswordResetServiceImpl.MAX_ATTEMPTS; i++) {
      assertThatThrownBy(
              () ->
                  service.resetPassword(
                      new ResetPasswordRequest("asha@example.com", "000000", "NewSecret@123")))
          .isInstanceOf(InvalidCredentialsException.class);
    }
    assertThat(active.getAttempts()).isEqualTo(PasswordResetServiceImpl.MAX_ATTEMPTS);
    assertThat(active.getUsedAt()).isEqualTo(NOW);
    verify(refreshTokenService, never()).revokeAll(any());
  }
}

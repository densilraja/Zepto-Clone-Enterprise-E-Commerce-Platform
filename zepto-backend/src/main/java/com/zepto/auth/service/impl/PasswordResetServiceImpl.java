package com.zepto.auth.service.impl;

import com.zepto.auth.dto.ResetPasswordRequest;
import com.zepto.auth.entity.PasswordResetOtp;
import com.zepto.auth.event.PasswordResetOtpEvent;
import com.zepto.auth.repository.PasswordResetOtpRepository;
import com.zepto.auth.service.PasswordResetService;
import com.zepto.auth.service.RefreshTokenService;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.InvalidCredentialsException;
import com.zepto.common.logging.MaskingUtils;
import com.zepto.security.TokenHasher;
import com.zepto.user.entity.User;
import com.zepto.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link PasswordResetService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetServiceImpl implements PasswordResetService {

  static final int OTP_VALID_MINUTES = 10;
  static final int MAX_ATTEMPTS = 5;
  static final String INVALID_OTP_MESSAGE = "Invalid or expired verification code";

  private static final SecureRandom RANDOM = new SecureRandom();

  private final UserRepository userRepository;
  private final PasswordResetOtpRepository otpRepository;
  private final PasswordEncoder passwordEncoder;
  private final RefreshTokenService refreshTokenService;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void requestOtp(String email) {
    String normalized = email.trim().toLowerCase(Locale.ROOT);
    User user = userRepository.findByEmail(normalized).orElse(null);
    if (user == null || !user.isEnabled()) {
      log.debug("Password reset ignored for {}", MaskingUtils.maskEmail(normalized));
      return;
    }
    Instant now = clock.instant();
    otpRepository.invalidateAllForUser(user.getId(), now);
    String otp = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    String hash = hashOtp(user.getId(), otp);
    Instant expiresAt = now.plus(Duration.ofMinutes(OTP_VALID_MINUTES));
    otpRepository.save(new PasswordResetOtp(user, hash, expiresAt));
    events.publishEvent(
        new PasswordResetOtpEvent(user.getEmail(), user.getFirstName(), otp, OTP_VALID_MINUTES));
    log.info("Issued password reset OTP for user {}", user.getId());
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(noRollbackFor = BusinessException.class)
  public void resetPassword(ResetPasswordRequest request) {
    String normalized = request.email().trim().toLowerCase(Locale.ROOT);
    User user = userRepository.findByEmail(normalized).orElse(null);
    if (user == null || !user.isEnabled()) {
      throw new InvalidCredentialsException(INVALID_OTP_MESSAGE);
    }
    Instant now = clock.instant();
    PasswordResetOtp record =
        otpRepository
            .findTopByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(user.getId())
            .orElseThrow(() -> new InvalidCredentialsException(INVALID_OTP_MESSAGE));
    if (!record.isUsableAt(now, MAX_ATTEMPTS)) {
      record.markUsed(now);
      throw new InvalidCredentialsException(INVALID_OTP_MESSAGE);
    }
    String expected = hashOtp(user.getId(), request.otp());
    if (!MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.UTF_8),
        record.getOtpHash().getBytes(StandardCharsets.UTF_8))) {
      record.recordFailedAttempt(MAX_ATTEMPTS, now);
      log.warn("Invalid password reset OTP attempt for user {}", user.getId());
      throw new InvalidCredentialsException(INVALID_OTP_MESSAGE);
    }
    record.markUsed(now);
    user.setPassword(passwordEncoder.encode(request.newPassword()));
    user.resetFailedLogins();
    refreshTokenService.revokeAll(user.getId());
    log.info("Password reset completed for user {}", user.getId());
  }

  /**
   * Computes a SHA-256 hex digest scoping the OTP to the user.
   *
   * @param userId account id
   * @param otp 6-digit code
   * @return hex digest
   */
  private static String hashOtp(Long userId, String otp) {
    return TokenHasher.sha256(userId + ":" + otp);
  }
}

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
 * A hashed one-time password-reset code sent to a user's email (table {@code password_reset_otps}).
 */
@Getter
@Entity
@Table(name = "password_reset_otps")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PasswordResetOtp extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private User user;

  @Column(name = "otp_hash", nullable = false, length = 64)
  private String otpHash;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "attempts", nullable = false)
  private int attempts;

  @Column(name = "used_at")
  private Instant usedAt;

  /**
   * Creates an unused OTP record.
   *
   * @param user account owner
   * @param otpHash SHA-256 hex digest of {@code userId:otp}
   * @param expiresAt expiry instant
   */
  public PasswordResetOtp(User user, String otpHash, Instant expiresAt) {
    this.user = user;
    this.otpHash = otpHash;
    this.expiresAt = expiresAt;
    this.attempts = 0;
  }

  /**
   * Checks whether this code is still valid at the given instant.
   *
   * @param now current time
   * @param maxAttempts maximum allowed failed attempts
   * @return {@code true} if unused, unexpired and below the attempt limit
   */
  public boolean isUsableAt(Instant now, int maxAttempts) {
    return usedAt == null && expiresAt.isAfter(now) && attempts < maxAttempts;
  }

  /**
   * Records a failed verification attempt and invalidates the code once the limit is reached.
   *
   * @param maxAttempts maximum allowed failed attempts
   * @param now current time
   */
  public void recordFailedAttempt(int maxAttempts, Instant now) {
    attempts++;
    if (attempts >= maxAttempts) {
      usedAt = now;
    }
  }

  /**
   * Marks the OTP as consumed.
   *
   * @param now current time
   */
  public void markUsed(Instant now) {
    usedAt = now;
  }
}

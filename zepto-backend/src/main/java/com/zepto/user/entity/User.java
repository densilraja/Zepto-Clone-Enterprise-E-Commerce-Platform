package com.zepto.user.entity;

import com.zepto.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A login account (table {@code users}).
 *
 * <p>Invariants: {@code email} and {@code phone} are unique; {@code password} always holds a BCrypt
 * hash, never the raw password; {@code failedLoginAttempts} is reset on a successful login.
 */
@Getter
@Setter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

  @Column(name = "first_name", nullable = false, length = 50)
  private String firstName;

  @Column(name = "last_name", nullable = false, length = 50)
  private String lastName;

  /** Login name; stored in lower case. */
  @Column(name = "email", nullable = false, unique = true, length = 254)
  private String email;

  /** BCrypt hash of the password. */
  @Column(name = "password", nullable = false, length = 100)
  private String password;

  /** 10-digit Indian mobile number. */
  @Column(name = "phone", nullable = false, unique = true, length = 15)
  private String phone;

  @Enumerated(EnumType.STRING)
  @Column(name = "role", nullable = false, length = 30)
  private UserRole role;

  /** Disabled accounts cannot log in or refresh tokens. */
  @Column(name = "enabled", nullable = false)
  private boolean enabled;

  /** Consecutive failed logins since the last success. */
  @Column(name = "failed_login_attempts", nullable = false)
  private int failedLoginAttempts;

  /** Login is refused until this instant; {@code null} when not locked. */
  @Column(name = "locked_until")
  private Instant lockedUntil;

  /**
   * Creates an enabled account.
   *
   * @param firstName given name
   * @param lastName family name
   * @param email login email, normalised to lower case
   * @param passwordHash BCrypt hash of the password
   * @param phone mobile number
   * @param role account role
   */
  @Builder
  public User(
      String firstName,
      String lastName,
      String email,
      String passwordHash,
      String phone,
      UserRole role) {
    this.firstName = firstName;
    this.lastName = lastName;
    this.email = email;
    this.password = passwordHash;
    this.phone = phone;
    this.role = role;
    this.enabled = true;
  }

  /**
   * Returns the display name.
   *
   * @return first and last name separated by a space
   */
  public String getFullName() {
    return firstName + " " + lastName;
  }

  /**
   * Tells whether login is currently refused because of repeated failures.
   *
   * @param now current time
   * @return {@code true} while the lock is active
   */
  public boolean isLockedAt(Instant now) {
    return lockedUntil != null && lockedUntil.isAfter(now);
  }

  /**
   * Counts a failed login and locks the account when the limit is reached.
   *
   * @param maxAttempts number of failures that triggers the lock
   * @param lockDuration how long the lock lasts
   * @param now current time
   */
  public void registerFailedLogin(int maxAttempts, Duration lockDuration, Instant now) {
    failedLoginAttempts++;
    if (failedLoginAttempts >= maxAttempts) {
      lockedUntil = now.plus(lockDuration);
      failedLoginAttempts = 0;
    }
  }

  /** Clears the failure counter and any lock after a successful login. */
  public void resetFailedLogins() {
    failedLoginAttempts = 0;
    lockedUntil = null;
  }
}

package com.zepto.auth.service.impl;

import com.zepto.auth.dto.AuthResponse;
import com.zepto.auth.dto.LoginRequest;
import com.zepto.auth.dto.RegisterRequest;
import com.zepto.auth.service.AuthProperties;
import com.zepto.auth.service.AuthResult;
import com.zepto.auth.service.AuthService;
import com.zepto.auth.service.RefreshTokenService;
import com.zepto.common.exception.AccountLockedException;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InvalidCredentialsException;
import com.zepto.common.exception.InvalidTokenException;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.logging.MaskingUtils;
import com.zepto.security.JwtService;
import com.zepto.security.TokenHasher;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.mapper.UserMapper;
import com.zepto.user.repository.UserRepository;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.repository.VendorRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default {@link AuthService}.
 *
 * <p>Login protects against credential stuffing and enumeration: the same message is returned for
 * an unknown email and a wrong password, a dummy BCrypt comparison keeps response times similar,
 * and an account is locked for {@code app.auth.lock-duration} after {@code
 * app.auth.max-failed-attempts} consecutive failures.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

  static final String BAD_CREDENTIALS = "Invalid email or password";
  static final String DUPLICATE_ACCOUNT = "An account with this email or phone already exists";

  private final UserRepository userRepository;
  private final VendorRepository vendorRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtService jwtService;
  private final RefreshTokenService refreshTokenService;
  private final AuthProperties authProperties;
  private final UserMapper userMapper;
  private final Clock clock;

  /** Hash compared against when the email is unknown, so timing does not reveal it. */
  private final AtomicReference<String> dummyHash = new AtomicReference<>();

  /** {@inheritDoc} */
  @Override
  @Transactional
  public AuthResult register(RegisterRequest request) {
    String email = normalizeEmail(request.email());
    if (userRepository.existsByEmail(email) || userRepository.existsByPhone(request.phone())) {
      throw new ResourceAlreadyExistsException(DUPLICATE_ACCOUNT);
    }
    User user =
        User.builder()
            .firstName(request.firstName().trim())
            .lastName(request.lastName().trim())
            .email(email)
            .phone(request.phone())
            .passwordHash(passwordEncoder.encode(request.password()))
            .role(UserRole.USER)
            .build();
    userRepository.save(user);
    log.info("Registered customer {}", MaskingUtils.maskEmail(email));
    return issueTokens(user, refreshTokenService.issue(user));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(noRollbackFor = BusinessException.class)
  public AuthResult login(LoginRequest request) {
    Instant now = clock.instant();
    User user = userRepository.findByEmail(normalizeEmail(request.email())).orElse(null);
    if (user == null) {
      passwordEncoder.matches(request.password(), dummyHash());
      throw new InvalidCredentialsException(BAD_CREDENTIALS);
    }
    if (user.isLockedAt(now)) {
      throw new AccountLockedException("Too many failed attempts; try again later");
    }
    if (!passwordEncoder.matches(request.password(), user.getPassword())) {
      user.registerFailedLogin(
          authProperties.maxFailedAttempts(), authProperties.lockDuration(), now);
      log.warn("Failed login for user {}", user.getId());
      throw new InvalidCredentialsException(BAD_CREDENTIALS);
    }
    user.resetFailedLogins();
    ensureMayLogIn(user);
    log.info("User {} logged in", user.getId());
    return issueTokens(user, refreshTokenService.issue(user));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(noRollbackFor = InvalidTokenException.class)
  public AuthResult refresh(String refreshToken) {
    RefreshTokenService.Rotation rotation = refreshTokenService.rotate(refreshToken);
    User user = rotation.user();
    if (!user.isEnabled()) {
      refreshTokenService.revokeAll(user.getId());
      throw new InvalidTokenException(RefreshTokenServiceImpl.INVALID_MESSAGE);
    }
    return issueTokens(user, rotation.newToken());
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void logout(String refreshToken) {
    refreshTokenService.revoke(refreshToken);
  }

  /**
   * Rejects disabled accounts and vendors that are not approved.
   *
   * @param user the authenticated account
   */
  private void ensureMayLogIn(User user) {
    if (!user.isEnabled()) {
      throw new BusinessException(ErrorCode.ACCOUNT_DISABLED, "This account is disabled");
    }
    if (user.getRole() == UserRole.VENDOR) {
      VendorStatus status =
          vendorRepository.findByUserId(user.getId()).map(v -> v.getStatus()).orElse(null);
      if (status != VendorStatus.APPROVED) {
        throw new BusinessException(
            ErrorCode.VENDOR_NOT_APPROVED,
            "Vendor account is "
                + (status == null ? "not registered" : status.name().toLowerCase(Locale.ROOT)));
      }
    }
  }

  /**
   * Builds the authentication result.
   *
   * @param user the account
   * @param refreshToken raw refresh token
   * @return the result
   */
  private AuthResult issueTokens(User user, String refreshToken) {
    String accessToken =
        jwtService.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
    AuthResponse response =
        new AuthResponse(
            accessToken, "Bearer", jwtService.accessTokenTtlSeconds(), userMapper.toResponse(user));
    return new AuthResult(response, refreshToken);
  }

  /**
   * Returns a BCrypt hash of a random value, computing it once.
   *
   * @return the dummy hash
   */
  private String dummyHash() {
    String hash = dummyHash.get();
    if (hash == null) {
      dummyHash.compareAndSet(null, passwordEncoder.encode(TokenHasher.newToken()));
      hash = dummyHash.get();
    }
    return hash;
  }

  /**
   * Normalises an email for lookups and storage.
   *
   * @param email raw email
   * @return trimmed lower-case email
   */
  private static String normalizeEmail(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }
}

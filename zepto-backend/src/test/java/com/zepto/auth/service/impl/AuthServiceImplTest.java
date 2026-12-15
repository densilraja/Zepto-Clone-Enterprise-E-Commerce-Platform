package com.zepto.auth.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.zepto.auth.dto.LoginRequest;
import com.zepto.auth.dto.RegisterRequest;
import com.zepto.auth.service.AuthProperties;
import com.zepto.auth.service.AuthResult;
import com.zepto.auth.service.RefreshTokenService;
import com.zepto.auth.service.RefreshTokenService.Rotation;
import com.zepto.common.exception.AccountLockedException;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InvalidCredentialsException;
import com.zepto.common.exception.InvalidTokenException;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.security.JwtService;
import com.zepto.support.Entities;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.mapper.UserMapperImpl;
import com.zepto.user.repository.UserRepository;
import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.repository.VendorRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Unit tests for {@link AuthServiceImpl} registration, login, refresh and logout flows. */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");
  private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

  @Mock private UserRepository userRepository;
  @Mock private VendorRepository vendorRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private JwtService jwtService;
  @Mock private RefreshTokenService refreshTokenService;

  private AuthServiceImpl service;

  @BeforeEach
  void setUp() {
    AuthProperties properties =
        new AuthProperties(3, LOCK_DURATION, "refresh_token", "/api/v1/auth", true);
    service =
        new AuthServiceImpl(
            userRepository,
            vendorRepository,
            passwordEncoder,
            jwtService,
            refreshTokenService,
            properties,
            new UserMapperImpl(),
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void registerNormalisesFieldsEncodesPasswordAndIssuesTokens() {
    RegisterRequest request =
        new RegisterRequest("  Asha ", " Verma  ", "  Asha@Example.COM ", "9876543210", "Str0ng!1");
    given(userRepository.existsByEmail("asha@example.com")).willReturn(false);
    given(userRepository.existsByPhone("9876543210")).willReturn(false);
    given(passwordEncoder.encode("Str0ng!1")).willReturn("encoded-hash");
    given(refreshTokenService.issue(any(User.class))).willReturn("refresh-raw");
    given(jwtService.generateAccessToken(null, "asha@example.com", UserRole.USER))
        .willReturn("access-jwt");
    given(jwtService.accessTokenTtlSeconds()).willReturn(900L);

    AuthResult result = service.register(request);

    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(captor.capture());
    User saved = captor.getValue();
    assertThat(saved.getFirstName()).isEqualTo("Asha");
    assertThat(saved.getLastName()).isEqualTo("Verma");
    assertThat(saved.getEmail()).isEqualTo("asha@example.com");
    assertThat(saved.getPhone()).isEqualTo("9876543210");
    assertThat(saved.getPassword()).isEqualTo("encoded-hash");
    assertThat(saved.getRole()).isEqualTo(UserRole.USER);
    assertThat(saved.isEnabled()).isTrue();

    assertThat(result.refreshToken()).isEqualTo("refresh-raw");
    assertThat(result.response().accessToken()).isEqualTo("access-jwt");
    assertThat(result.response().tokenType()).isEqualTo("Bearer");
    assertThat(result.response().expiresIn()).isEqualTo(900L);
    assertThat(result.response().user().email()).isEqualTo("asha@example.com");
  }

  @Test
  void registerRejectsDuplicateEmail() {
    RegisterRequest request =
        new RegisterRequest("Asha", "Verma", "ASHA@example.com", "9876543210", "Str0ng!1");
    given(userRepository.existsByEmail("asha@example.com")).willReturn(true);

    assertThatThrownBy(() -> service.register(request))
        .isInstanceOf(ResourceAlreadyExistsException.class)
        .hasMessage(AuthServiceImpl.DUPLICATE_ACCOUNT);

    verify(userRepository, never()).save(any());
    verifyNoInteractions(jwtService, refreshTokenService);
  }

  @Test
  void registerRejectsDuplicatePhone() {
    RegisterRequest request =
        new RegisterRequest("Asha", "Verma", "asha@example.com", "9876543210", "Str0ng!1");
    given(userRepository.existsByEmail("asha@example.com")).willReturn(false);
    given(userRepository.existsByPhone("9876543210")).willReturn(true);

    assertThatThrownBy(() -> service.register(request))
        .isInstanceOf(ResourceAlreadyExistsException.class)
        .hasMessage(AuthServiceImpl.DUPLICATE_ACCOUNT);

    verify(userRepository, never()).save(any());
    verifyNoInteractions(jwtService, refreshTokenService);
  }

  @Test
  void loginSucceedsForCustomerAndResetsFailedAttempts() {
    User user = customer(10L);
    user.registerFailedLogin(3, LOCK_DURATION, NOW.minusSeconds(60));
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(user));
    given(passwordEncoder.matches("Str0ng!1", "hash")).willReturn(true);
    given(refreshTokenService.issue(user)).willReturn("refresh-1");
    given(jwtService.generateAccessToken(10L, "asha@example.com", UserRole.USER))
        .willReturn("jwt-1");
    given(jwtService.accessTokenTtlSeconds()).willReturn(900L);

    AuthResult result = service.login(new LoginRequest("  ASHA@example.com ", "Str0ng!1"));

    assertThat(user.getFailedLoginAttempts()).isZero();
    assertThat(user.getLockedUntil()).isNull();
    assertThat(result.refreshToken()).isEqualTo("refresh-1");
    assertThat(result.response().accessToken()).isEqualTo("jwt-1");
    assertThat(result.response().user().id()).isEqualTo(10L);
  }

  @Test
  void loginSucceedsForApprovedVendor() {
    User vendorUser = userWithRole(20L, UserRole.VENDOR);
    Vendor vendor = vendorFor(vendorUser, VendorStatus.APPROVED);
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(vendorUser));
    given(passwordEncoder.matches("Str0ng!1", "hash")).willReturn(true);
    given(vendorRepository.findByUserId(20L)).willReturn(Optional.of(vendor));
    given(refreshTokenService.issue(vendorUser)).willReturn("vendor-refresh");
    given(jwtService.generateAccessToken(20L, "asha@example.com", UserRole.VENDOR))
        .willReturn("vendor-jwt");
    given(jwtService.accessTokenTtlSeconds()).willReturn(900L);

    AuthResult result = service.login(new LoginRequest("asha@example.com", "Str0ng!1"));

    assertThat(result.response().accessToken()).isEqualTo("vendor-jwt");
    assertThat(result.refreshToken()).isEqualTo("vendor-refresh");
  }

  @Test
  void loginRejectsUnknownEmailAfterDummyHashCheck() {
    given(userRepository.findByEmail("nobody@example.com")).willReturn(Optional.empty());
    given(passwordEncoder.encode(anyString())).willReturn("dummy-hash");
    given(passwordEncoder.matches("secret", "dummy-hash")).willReturn(false);

    assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", "secret")))
        .isInstanceOf(InvalidCredentialsException.class)
        .hasMessage(AuthServiceImpl.BAD_CREDENTIALS);

    verify(passwordEncoder).matches("secret", "dummy-hash");
    verifyNoInteractions(jwtService, refreshTokenService);
  }

  @Test
  void loginRejectsLockedAccountBeforeCheckingPassword() {
    User user = customer(11L);
    user.setLockedUntil(NOW.plusSeconds(300));
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(user));

    assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", "Str0ng!1")))
        .isInstanceOf(AccountLockedException.class)
        .hasMessageContaining("Too many failed attempts");

    verifyNoInteractions(passwordEncoder, jwtService, refreshTokenService);
  }

  @Test
  void loginCountsFailedAttemptsAndLocksAccountAtLimit() {
    User user = customer(12L);
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(user));
    given(passwordEncoder.matches("wrong", "hash")).willReturn(false);

    for (int i = 1; i <= 2; i++) {
      assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", "wrong")))
          .isInstanceOf(InvalidCredentialsException.class)
          .hasMessage(AuthServiceImpl.BAD_CREDENTIALS);
      assertThat(user.getFailedLoginAttempts()).isEqualTo(i);
      assertThat(user.isLockedAt(NOW)).isFalse();
    }

    assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", "wrong")))
        .isInstanceOf(InvalidCredentialsException.class);
    assertThat(user.isLockedAt(NOW)).isTrue();
    assertThat(user.getLockedUntil()).isEqualTo(NOW.plus(LOCK_DURATION));
    assertThat(user.getFailedLoginAttempts()).isZero();
  }

  @Test
  void loginRejectsDisabledAccount() {
    User user = customer(13L);
    user.setEnabled(false);
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(user));
    given(passwordEncoder.matches("Str0ng!1", "hash")).willReturn(true);

    assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", "Str0ng!1")))
        .isInstanceOf(BusinessException.class)
        .extracting("errorCode")
        .isEqualTo(ErrorCode.ACCOUNT_DISABLED);

    verifyNoInteractions(jwtService, refreshTokenService);
  }

  @Test
  void loginRejectsPendingSuspendedAndUnregisteredVendors() {
    User vendorUser = userWithRole(21L, UserRole.VENDOR);
    given(userRepository.findByEmail("asha@example.com")).willReturn(Optional.of(vendorUser));
    given(passwordEncoder.matches("Str0ng!1", "hash")).willReturn(true);

    given(vendorRepository.findByUserId(21L))
        .willReturn(Optional.of(vendorFor(vendorUser, VendorStatus.PENDING)));
    assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", "Str0ng!1")))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("pending")
        .extracting("errorCode")
        .isEqualTo(ErrorCode.VENDOR_NOT_APPROVED);

    given(vendorRepository.findByUserId(21L))
        .willReturn(Optional.of(vendorFor(vendorUser, VendorStatus.SUSPENDED)));
    assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", "Str0ng!1")))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("suspended")
        .extracting("errorCode")
        .isEqualTo(ErrorCode.VENDOR_NOT_APPROVED);

    given(vendorRepository.findByUserId(21L)).willReturn(Optional.empty());
    assertThatThrownBy(() -> service.login(new LoginRequest("asha@example.com", "Str0ng!1")))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("not registered")
        .extracting("errorCode")
        .isEqualTo(ErrorCode.VENDOR_NOT_APPROVED);
  }

  @Test
  void refreshRotatesTokenAndIssuesNewAccessToken() {
    User user = customer(30L);
    given(refreshTokenService.rotate("old-token")).willReturn(new Rotation(user, "new-token"));
    given(jwtService.generateAccessToken(30L, "asha@example.com", UserRole.USER))
        .willReturn("fresh-jwt");
    given(jwtService.accessTokenTtlSeconds()).willReturn(900L);

    AuthResult result = service.refresh("old-token");

    assertThat(result.refreshToken()).isEqualTo("new-token");
    assertThat(result.response().accessToken()).isEqualTo("fresh-jwt");
    assertThat(result.response().user().id()).isEqualTo(30L);
  }

  @Test
  void refreshRevokesAllTokensAndRejectsDisabledUser() {
    User user = customer(31L);
    user.setEnabled(false);
    given(refreshTokenService.rotate("old-token")).willReturn(new Rotation(user, "new-token"));

    assertThatThrownBy(() -> service.refresh("old-token"))
        .isInstanceOf(InvalidTokenException.class)
        .hasMessage(RefreshTokenServiceImpl.INVALID_MESSAGE);

    verify(refreshTokenService).revokeAll(31L);
    verifyNoInteractions(jwtService);
  }

  @Test
  void refreshPropagatesInvalidTokenFailure() {
    given(refreshTokenService.rotate("bad-token"))
        .willThrow(new InvalidTokenException(RefreshTokenServiceImpl.INVALID_MESSAGE));

    assertThatThrownBy(() -> service.refresh("bad-token"))
        .isInstanceOf(InvalidTokenException.class);

    verifyNoInteractions(jwtService);
  }

  @Test
  void logoutDelegatesToRefreshTokenService() {
    service.logout("raw-token");
    verify(refreshTokenService).revoke("raw-token");
  }

  private static User customer(long id) {
    return userWithRole(id, UserRole.USER);
  }

  private static User userWithRole(long id, UserRole role) {
    return Entities.withId(
        User.builder()
            .firstName("Asha")
            .lastName("Verma")
            .email("asha@example.com")
            .phone("9876543210")
            .passwordHash("hash")
            .role(role)
            .build(),
        id);
  }

  private static Vendor vendorFor(User owner, VendorStatus status) {
    Vendor vendor =
        Entities.withId(
            Vendor.builder()
                .shopName("Fresh Mart")
                .gstNumber("29ABCDE1234F1Z5")
                .businessType(BusinessType.GROCERY)
                .user(owner)
                .build(),
            100L);
    vendor.setStatus(status);
    return vendor;
  }
}

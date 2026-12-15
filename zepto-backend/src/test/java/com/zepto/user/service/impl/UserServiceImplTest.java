package com.zepto.user.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.zepto.auth.service.RefreshTokenService;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InvalidCredentialsException;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.support.Entities;
import com.zepto.user.dto.ChangePasswordRequest;
import com.zepto.user.dto.UpdateProfileRequest;
import com.zepto.user.dto.UserResponse;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.mapper.UserMapperImpl;
import com.zepto.user.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Unit tests for {@link UserServiceImpl} profile, password and admin account management. */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private RefreshTokenService refreshTokenService;

  private UserServiceImpl service;

  @BeforeEach
  void setUp() {
    service =
        new UserServiceImpl(
            userRepository, new UserMapperImpl(), passwordEncoder, refreshTokenService);
  }

  @Test
  void getProfileReturnsMappedUser() {
    User user = user(1L, "9876543210");
    given(userRepository.findById(1L)).willReturn(Optional.of(user));

    UserResponse response = service.getProfile(1L);

    assertThat(response.id()).isEqualTo(1L);
    assertThat(response.email()).isEqualTo("asha@example.com");
    assertThat(response.firstName()).isEqualTo("Asha");
  }

  @Test
  void getProfileThrowsWhenNotFound() {
    given(userRepository.findById(99L)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.getProfile(99L)).isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void updateProfileTrimsNamesAndUpdatesUniquePhone() {
    User user = user(1L, "9876543210");
    given(userRepository.findById(1L)).willReturn(Optional.of(user));
    given(userRepository.existsByPhone("9123456789")).willReturn(false);

    UserResponse response =
        service.updateProfile(1L, new UpdateProfileRequest("  Priya ", " Sharma ", "9123456789"));

    assertThat(response.firstName()).isEqualTo("Priya");
    assertThat(response.lastName()).isEqualTo("Sharma");
    assertThat(response.phone()).isEqualTo("9123456789");
  }

  @Test
  void updateProfileSkipsPhoneCheckWhenPhoneIsUnchanged() {
    User user = user(1L, "9876543210");
    given(userRepository.findById(1L)).willReturn(Optional.of(user));

    UserResponse response =
        service.updateProfile(1L, new UpdateProfileRequest("Asha", "Patel", "9876543210"));

    assertThat(response.lastName()).isEqualTo("Patel");
    verify(userRepository, never()).existsByPhone(anyString());
  }

  @Test
  void updateProfileRejectsAlreadyRegisteredPhone() {
    User user = user(1L, "9876543210");
    given(userRepository.findById(1L)).willReturn(Optional.of(user));
    given(userRepository.existsByPhone("9999999999")).willReturn(true);

    assertThatThrownBy(
            () ->
                service.updateProfile(1L, new UpdateProfileRequest("Asha", "Verma", "9999999999")))
        .isInstanceOf(ResourceAlreadyExistsException.class)
        .hasMessageContaining("Phone number is already registered");
  }

  @Test
  void updateProfileThrowsWhenUserNotFound() {
    given(userRepository.findById(5L)).willReturn(Optional.empty());

    assertThatThrownBy(
            () ->
                service.updateProfile(5L, new UpdateProfileRequest("Asha", "Verma", "9876543210")))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void changePasswordUpdatesHashAndRevokesAllTokens() {
    User user = user(2L, "9876543210");
    given(userRepository.findById(2L)).willReturn(Optional.of(user));
    given(passwordEncoder.matches("OldPass!1", "stored-hash")).willReturn(true);
    given(passwordEncoder.encode("NewPass!2")).willReturn("new-hash");

    service.changePassword(2L, new ChangePasswordRequest("OldPass!1", "NewPass!2"));

    assertThat(user.getPassword()).isEqualTo("new-hash");
    verify(refreshTokenService).revokeAll(2L);
  }

  @Test
  void changePasswordRejectsIncorrectCurrentPassword() {
    User user = user(2L, "9876543210");
    given(userRepository.findById(2L)).willReturn(Optional.of(user));
    given(passwordEncoder.matches("Wrong!1", "stored-hash")).willReturn(false);

    assertThatThrownBy(
            () -> service.changePassword(2L, new ChangePasswordRequest("Wrong!1", "NewPass!2")))
        .isInstanceOf(InvalidCredentialsException.class)
        .hasMessageContaining("Current password is incorrect");

    verify(passwordEncoder, never()).encode(anyString());
    verifyNoInteractions(refreshTokenService);
  }

  @Test
  void changePasswordThrowsWhenUserNotFound() {
    given(userRepository.findById(404L)).willReturn(Optional.empty());

    assertThatThrownBy(
            () -> service.changePassword(404L, new ChangePasswordRequest("Old!1", "New!2")))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void searchNormalisesQueryAndReturnsPage() {
    Pageable pageable = PageRequest.of(0, 10);
    User user = user(1L, "9876543210");
    given(userRepository.search(UserRole.USER, "asha", pageable))
        .willReturn(new PageImpl<>(List.of(user)));
    given(userRepository.search(null, null, pageable)).willReturn(new PageImpl<>(List.of(user)));

    PageResponse<UserResponse> filtered = service.search(UserRole.USER, "  asha  ", pageable);
    PageResponse<UserResponse> blank = service.search(null, "   ", pageable);

    assertThat(filtered.content()).hasSize(1);
    assertThat(filtered.content().getFirst().email()).isEqualTo("asha@example.com");
    assertThat(blank.content()).hasSize(1);
  }

  @Test
  void getByIdReturnsUserAndThrowsWhenMissing() {
    User user = user(7L, "9876543210");
    given(userRepository.findById(7L)).willReturn(Optional.of(user));
    given(userRepository.findById(8L)).willReturn(Optional.empty());

    assertThat(service.getById(7L).id()).isEqualTo(7L);
    assertThatThrownBy(() -> service.getById(8L)).isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void setEnabledDisablesAccountAndRevokesTokens() {
    User target = user(10L, "9876543210");
    given(userRepository.findById(10L)).willReturn(Optional.of(target));

    UserResponse response = service.setEnabled(1L, 10L, false);

    assertThat(response.enabled()).isFalse();
    assertThat(target.isEnabled()).isFalse();
    verify(refreshTokenService).revokeAll(10L);
  }

  @Test
  void setEnabledReEnablesAccountWithoutRevokingTokens() {
    User target = user(10L, "9876543210");
    target.setEnabled(false);
    given(userRepository.findById(10L)).willReturn(Optional.of(target));

    UserResponse response = service.setEnabled(1L, 10L, true);

    assertThat(response.enabled()).isTrue();
    assertThat(target.isEnabled()).isTrue();
    verifyNoInteractions(refreshTokenService);
  }

  @Test
  void setEnabledPreventsAdminFromDisablingOwnAccount() {
    assertThatThrownBy(() -> service.setEnabled(1L, 1L, false))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("disable their own account")
        .extracting("errorCode")
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);

    verifyNoInteractions(userRepository, refreshTokenService);
  }

  @Test
  void setEnabledThrowsWhenTargetUserNotFound() {
    given(userRepository.findById(77L)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.setEnabled(1L, 77L, false))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  private static User user(long id, String phone) {
    return Entities.withId(
        User.builder()
            .firstName("Asha")
            .lastName("Verma")
            .email("asha@example.com")
            .phone(phone)
            .passwordHash("stored-hash")
            .role(UserRole.USER)
            .build(),
        id);
  }
}

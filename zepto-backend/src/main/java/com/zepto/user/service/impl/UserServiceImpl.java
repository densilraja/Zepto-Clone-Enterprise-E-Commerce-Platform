package com.zepto.user.service.impl;

import com.zepto.auth.service.RefreshTokenService;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InvalidCredentialsException;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.user.dto.ChangePasswordRequest;
import com.zepto.user.dto.UpdateProfileRequest;
import com.zepto.user.dto.UserResponse;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.mapper.UserMapper;
import com.zepto.user.repository.UserRepository;
import com.zepto.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link UserService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

  private final UserRepository userRepository;
  private final UserMapper userMapper;
  private final PasswordEncoder passwordEncoder;
  private final RefreshTokenService refreshTokenService;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public UserResponse getProfile(Long userId) {
    return userMapper.toResponse(load(userId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
    User user = load(userId);
    if (!user.getPhone().equals(request.phone()) && userRepository.existsByPhone(request.phone())) {
      throw new ResourceAlreadyExistsException("Phone number is already registered");
    }
    user.setFirstName(request.firstName().trim());
    user.setLastName(request.lastName().trim());
    user.setPhone(request.phone());
    log.info("User {} updated their profile", userId);
    return userMapper.toResponse(user);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void changePassword(Long userId, ChangePasswordRequest request) {
    User user = load(userId);
    if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
      throw new InvalidCredentialsException("Current password is incorrect");
    }
    user.setPassword(passwordEncoder.encode(request.newPassword()));
    refreshTokenService.revokeAll(userId);
    log.info("User {} changed their password", userId);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<UserResponse> search(UserRole role, String query, Pageable pageable) {
    String normalized = query == null || query.isBlank() ? null : query.trim();
    return PageResponse.from(
        userRepository.search(role, normalized, pageable), userMapper::toResponse);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public UserResponse getById(Long userId) {
    return userMapper.toResponse(load(userId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public UserResponse setEnabled(Long adminId, Long userId, boolean enabled) {
    if (adminId.equals(userId) && !enabled) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION, "Administrators cannot disable their own account");
    }
    User user = load(userId);
    user.setEnabled(enabled);
    if (!enabled) {
      refreshTokenService.revokeAll(userId);
    }
    log.info("Admin {} set user {} enabled={}", adminId, userId, enabled);
    return userMapper.toResponse(user);
  }

  /**
   * Loads an account or fails with 404.
   *
   * @param userId account id
   * @return the account
   */
  private User load(Long userId) {
    return userRepository
        .findById(userId)
        .orElseThrow(() -> ResourceNotFoundException.of("User", userId));
  }
}

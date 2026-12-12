package com.zepto.user.service;

import com.zepto.common.web.PageResponse;
import com.zepto.user.dto.ChangePasswordRequest;
import com.zepto.user.dto.UpdateProfileRequest;
import com.zepto.user.dto.UserResponse;
import com.zepto.user.entity.UserRole;
import org.springframework.data.domain.Pageable;

/** Profile management for the current user and account administration for admins. */
public interface UserService {

  /**
   * Returns the profile of a user.
   *
   * @param userId id from the security context
   * @return the profile
   * @throws com.zepto.common.exception.ResourceNotFoundException if the account no longer exists
   */
  UserResponse getProfile(Long userId);

  /**
   * Updates name and phone.
   *
   * @param userId id from the security context
   * @param request new values
   * @return the updated profile
   * @throws com.zepto.common.exception.ResourceAlreadyExistsException if the phone is taken
   */
  UserResponse updateProfile(Long userId, UpdateProfileRequest request);

  /**
   * Changes the password after checking the current one, and revokes all refresh tokens so other
   * sessions must log in again.
   *
   * @param userId id from the security context
   * @param request current and new password
   * @throws com.zepto.common.exception.InvalidCredentialsException if the current password is wrong
   */
  void changePassword(Long userId, ChangePasswordRequest request);

  /**
   * Searches accounts.
   *
   * @param role optional role filter
   * @param query optional name or email fragment
   * @param pageable page request
   * @return one page of accounts
   */
  PageResponse<UserResponse> search(UserRole role, String query, Pageable pageable);

  /**
   * Returns any account by id.
   *
   * @param userId account id
   * @return the account
   */
  UserResponse getById(Long userId);

  /**
   * Enables or disables an account. Disabling revokes its refresh tokens.
   *
   * @param adminId id of the acting administrator
   * @param userId account to change
   * @param enabled new state
   * @return the updated account
   * @throws com.zepto.common.exception.BusinessException if an admin tries to disable themselves
   */
  UserResponse setEnabled(Long adminId, Long userId, boolean enabled);
}

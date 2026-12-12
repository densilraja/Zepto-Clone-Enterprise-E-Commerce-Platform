package com.zepto.user.dto;

import com.zepto.user.entity.UserRole;
import java.time.Instant;

/**
 * Public view of an account. Never contains the password hash or lock state.
 *
 * @param id account id
 * @param firstName given name
 * @param lastName family name
 * @param email login email
 * @param phone mobile number
 * @param role account role
 * @param enabled whether the account may log in
 * @param createdAt registration time (UTC)
 */
public record UserResponse(
    Long id,
    String firstName,
    String lastName,
    String email,
    String phone,
    UserRole role,
    boolean enabled,
    Instant createdAt) {}

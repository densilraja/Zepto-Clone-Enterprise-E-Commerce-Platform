package com.zepto.auth.dto;

import com.zepto.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Result of register, login and refresh. The refresh token is not in the body: it is set as an
 * {@code HttpOnly} cookie.
 *
 * @param accessToken short-lived JWT for the {@code Authorization: Bearer} header
 * @param tokenType always {@code Bearer}
 * @param expiresIn access-token lifetime in seconds
 * @param user the authenticated account
 */
@Schema(description = "Access token and the authenticated user")
public record AuthResponse(
    String accessToken,
    @Schema(example = "Bearer") String tokenType,
    @Schema(example = "900") long expiresIn,
    UserResponse user) {}

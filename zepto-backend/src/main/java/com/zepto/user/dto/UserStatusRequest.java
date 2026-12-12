package com.zepto.user.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Admin request to enable or disable an account.
 *
 * @param enabled new state
 */
public record UserStatusRequest(@NotNull Boolean enabled) {}

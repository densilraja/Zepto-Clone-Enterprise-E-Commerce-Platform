package com.zepto.user.dto;

import com.zepto.common.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Profile changes a user may make. Email and role cannot be changed here.
 *
 * @param firstName given name
 * @param lastName family name
 * @param phone 10-digit Indian mobile number
 */
public record UpdateProfileRequest(
    @NotBlank @Size(max = 50) String firstName,
    @NotBlank @Size(max = 50) String lastName,
    @NotBlank
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE)
        String phone) {}

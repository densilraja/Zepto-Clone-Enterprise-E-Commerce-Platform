package com.zepto.auth.service;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Login protection and refresh-cookie settings ({@code app.auth.*}).
 *
 * @param maxFailedAttempts failed logins that lock an account
 * @param lockDuration how long a locked account stays locked
 * @param refreshCookieName name of the refresh-token cookie
 * @param refreshCookiePath path the cookie is sent to
 * @param refreshCookieSecure whether the cookie needs HTTPS; only {@code false} on local HTTP
 */
@Validated
@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(
    @Positive int maxFailedAttempts,
    @NotNull Duration lockDuration,
    @NotBlank String refreshCookieName,
    @NotBlank String refreshCookiePath,
    boolean refreshCookieSecure) {}

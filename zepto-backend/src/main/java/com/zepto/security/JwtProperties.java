package com.zepto.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT settings ({@code app.jwt.*}). Validated at start-up: the application refuses to start without
 * a secret.
 *
 * @param secret Base64-encoded HMAC key of at least 256 bits ({@code JWT_SECRET})
 * @param issuer value of the {@code iss} claim
 * @param audience value of the {@code aud} claim
 * @param accessTokenTtl lifetime of access tokens ({@code JWT_ACCESS_TTL}, default 15 minutes)
 * @param refreshTokenTtl lifetime of refresh tokens ({@code JWT_REFRESH_TTL}, default 7 days)
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
    @NotBlank String secret,
    @NotBlank String issuer,
    @NotBlank String audience,
    @NotNull Duration accessTokenTtl,
    @NotNull Duration refreshTokenTtl) {}

package com.zepto.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Security-header and API-docs exposure settings ({@code app.security.*}).
 *
 * @param hstsEnabled send {@code Strict-Transport-Security}; enable in production behind HTTPS
 * @param apiDocsPublic allow anonymous access to Swagger UI and the OpenAPI document
 */
@ConfigurationProperties(prefix = "app.security")
public record SecurityHeadersProperties(boolean hstsEnabled, boolean apiDocsPublic) {}

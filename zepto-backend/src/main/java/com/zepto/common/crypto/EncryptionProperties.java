package com.zepto.common.crypto;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for AES-256-GCM HTTP request and response payload encryption.
 *
 * @param enabled whether payload encryption is active for {@code /api/v1/**}
 * @param secret base64-encoded 32-byte (256-bit) AES key shared with the frontend client
 */
@ConfigurationProperties(prefix = "app.encryption")
public record EncryptionProperties(boolean enabled, String secret) {}

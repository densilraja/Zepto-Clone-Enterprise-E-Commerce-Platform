package com.zepto.common.crypto;

/**
 * JSON envelope carrying an AES-256-GCM encrypted payload encoded as Base64 ({@code iv ||
 * ciphertext || authTag}).
 *
 * @param payload base64-encoded encrypted payload
 */
public record EncryptedPayload(String payload) {}

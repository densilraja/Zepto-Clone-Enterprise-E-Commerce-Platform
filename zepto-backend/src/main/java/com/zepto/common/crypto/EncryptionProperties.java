package com.zepto.common.crypto;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * Configuration for AES-256-GCM HTTP request and response payload encryption with zero-downtime key
 * rotation via {@code X-Key-Id}.
 *
 * @param enabled whether payload encryption is active for {@code /api/v1/**}
 * @param secret base64-encoded 32-byte (256-bit) active AES key
 * @param keyId version identifier of the active key (defaults to {@code v1})
 * @param previousKeys optional map of retired {@code keyId -> base64Key} accepted for decryption
 *     during a rolling key rotation window
 */
@ConfigurationProperties(prefix = "app.encryption")
public record EncryptionProperties(
    boolean enabled, String secret, String keyId, Map<String, String> previousKeys) {

  /**
   * Normalizes defaults and copies {@code previousKeys} defensively.
   *
   * @param enabled whether encryption is enabled
   * @param secret active base64 key
   * @param keyId active key version
   * @param previousKeys retired keys for rotation
   */
  @ConstructorBinding
  public EncryptionProperties {
    keyId = (keyId == null || keyId.isBlank()) ? "v1" : keyId.trim();
    previousKeys = previousKeys == null ? Map.of() : Map.copyOf(previousKeys);
  }

  /**
   * Convenience constructor for single-key configurations.
   *
   * @param enabled whether encryption is enabled
   * @param secret active base64 key
   */
  public EncryptionProperties(boolean enabled, String secret) {
    this(enabled, secret, "v1", Map.of());
  }
}

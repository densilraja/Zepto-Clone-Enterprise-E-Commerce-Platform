package com.zepto.common.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/**
 * Encrypts and decrypts UTF-8 JSON payloads using AES-256-GCM with {@code X-Key-Id} key versioning
 * for zero-downtime key rotation.
 *
 * <p>Wire format: {@code Base64(12-byte random IV || ciphertext || 16-byte GCM auth tag)}.
 */
@Service
public class AesGcmCryptoService {

  private static final String ALGORITHM = "AES";
  private static final String TRANSFORMATION = "AES/GCM/NoPadding";
  private static final int KEY_BYTES = 32;
  private static final int IV_BYTES = 12;
  private static final int TAG_BITS = 128;
  private static final int MIN_DECODED_BYTES = IV_BYTES + (TAG_BITS / 8);

  private final String activeKeyId;
  private final SecretKey activeKey;
  private final Map<String, SecretKey> keysById;
  private final SecureRandom secureRandom = new SecureRandom();

  /**
   * Initializes the crypto service and validates all configured AES-256 keys.
   *
   * @param properties encryption configuration
   */
  public AesGcmCryptoService(EncryptionProperties properties) {
    this.activeKeyId = properties.keyId();
    if (properties.secret() == null || properties.secret().isBlank()) {
      if (properties.enabled()) {
        throw new IllegalStateException(
            "app.encryption.secret must be set when app.encryption.enabled is true");
      }
      this.activeKey = null;
      this.keysById = Map.of();
      return;
    }
    this.activeKey = decodeKey(properties.secret(), "app.encryption.secret");
    Map<String, SecretKey> map = new LinkedHashMap<>();
    map.put(activeKeyId, activeKey);
    for (Map.Entry<String, String> entry : properties.previousKeys().entrySet()) {
      if (entry.getValue() != null && !entry.getValue().isBlank()) {
        map.put(
            entry.getKey().trim(),
            decodeKey(entry.getValue(), "app.encryption.previous-keys." + entry.getKey()));
      }
    }
    this.keysById = Collections.unmodifiableMap(map);
  }

  /**
   * Returns the active key version identifier advertised via {@code X-Key-Id}.
   *
   * @return active key id
   */
  public String activeKeyId() {
    return activeKeyId;
  }

  /**
   * Encrypts a UTF-8 plaintext string using the active AES-256 key.
   *
   * @param plaintext raw JSON or text payload
   * @return Base64-encoded {@code iv || ciphertext || tag}
   */
  public String encrypt(String plaintext) {
    SecretKey key = requireActiveKey();
    byte[] iv = new byte[IV_BYTES];
    secureRandom.nextBytes(iv);
    try {
      Cipher cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
      byte[] cipherText = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
      byte[] combined = new byte[IV_BYTES + cipherText.length];
      System.arraycopy(iv, 0, combined, 0, IV_BYTES);
      System.arraycopy(cipherText, 0, combined, IV_BYTES, cipherText.length);
      return Base64.getEncoder().encodeToString(combined);
    } catch (GeneralSecurityException ex) {
      throw new PayloadEncryptionException("Failed to encrypt payload", ex);
    }
  }

  /**
   * Decrypts a Base64-encoded AES-256-GCM payload using the active key (or any rotated key).
   *
   * @param base64Payload Base64-encoded {@code iv || ciphertext || tag}
   * @return decrypted UTF-8 string
   */
  public String decrypt(String base64Payload) {
    return decrypt(base64Payload, null);
  }

  /**
   * Decrypts a Base64-encoded AES-256-GCM payload using the specified {@code keyId}, or trying all
   * configured keys if {@code keyId} is omitted.
   *
   * @param base64Payload Base64-encoded {@code iv || ciphertext || tag}
   * @param keyId optional {@code X-Key-Id} header value
   * @return decrypted UTF-8 string
   */
  public String decrypt(String base64Payload, String keyId) {
    requireActiveKey();
    byte[] combined = decodeCipherPayload(base64Payload);
    if (keyId != null && !keyId.isBlank()) {
      SecretKey target = keysById.get(keyId.trim());
      if (target == null) {
        throw new PayloadEncryptionException("Unknown encryption key id: " + keyId.trim());
      }
      return decryptWithKey(combined, target);
    }
    PayloadEncryptionException lastError = null;
    for (SecretKey candidate : keysById.values()) {
      try {
        return decryptWithKey(combined, candidate);
      } catch (PayloadEncryptionException ex) {
        lastError = ex;
      }
    }
    throw lastError != null
        ? lastError
        : new PayloadEncryptionException("Encrypted payload failed authentication");
  }

  /**
   * Validates and decodes a Base64 AES-256 key.
   *
   * @param raw Base64 key string
   * @param propertyName configuration property name for error messages
   * @return validated {@link SecretKey}
   */
  private static SecretKey decodeKey(String raw, String propertyName) {
    byte[] decoded;
    try {
      decoded = Base64.getDecoder().decode(raw.trim());
    } catch (IllegalArgumentException ex) {
      throw new IllegalStateException(propertyName + " must be valid Base64", ex);
    }
    if (decoded.length != KEY_BYTES) {
      throw new IllegalStateException(propertyName + " must decode to exactly 32 bytes (256 bits)");
    }
    return new SecretKeySpec(decoded, ALGORITHM);
  }

  /**
   * Decodes and validates minimum length of an incoming Base64 payload.
   *
   * @param base64Payload encoded payload
   * @return raw bytes ({@code iv || ciphertext || tag})
   */
  private static byte[] decodeCipherPayload(String base64Payload) {
    if (base64Payload == null || base64Payload.isBlank()) {
      throw new PayloadEncryptionException("Encrypted payload must not be empty");
    }
    byte[] combined;
    try {
      combined = Base64.getDecoder().decode(base64Payload.trim());
    } catch (IllegalArgumentException ex) {
      throw new PayloadEncryptionException("Encrypted payload is not valid Base64", ex);
    }
    if (combined.length < MIN_DECODED_BYTES) {
      throw new PayloadEncryptionException("Encrypted payload is truncated or invalid");
    }
    return combined;
  }

  /**
   * Decrypts raw {@code iv || ciphertext || tag} bytes using one specific key.
   *
   * @param combined decoded payload bytes
   * @param key AES-256 key
   * @return decrypted UTF-8 string
   */
  private static String decryptWithKey(byte[] combined, SecretKey key) {
    byte[] iv = new byte[IV_BYTES];
    byte[] cipherText = new byte[combined.length - IV_BYTES];
    System.arraycopy(combined, 0, iv, 0, IV_BYTES);
    System.arraycopy(combined, IV_BYTES, cipherText, 0, cipherText.length);
    try {
      Cipher cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
      return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
    } catch (GeneralSecurityException ex) {
      throw new PayloadEncryptionException("Encrypted payload failed authentication", ex);
    }
  }

  /**
   * Returns the active AES key or throws if encryption was not configured.
   *
   * @return the active secret key
   */
  private SecretKey requireActiveKey() {
    if (activeKey == null) {
      throw new IllegalStateException("Encryption key is not configured");
    }
    return activeKey;
  }
}

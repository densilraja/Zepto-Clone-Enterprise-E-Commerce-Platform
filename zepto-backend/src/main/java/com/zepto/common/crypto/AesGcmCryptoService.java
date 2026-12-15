package com.zepto.common.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/**
 * Encrypts and decrypts UTF-8 JSON payloads using AES-256-GCM.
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

  private final SecretKey secretKey;
  private final SecureRandom secureRandom = new SecureRandom();

  /**
   * Initializes the crypto service from {@link EncryptionProperties}.
   *
   * @param properties encryption configuration
   */
  public AesGcmCryptoService(EncryptionProperties properties) {
    if (properties.secret() == null || properties.secret().isBlank()) {
      if (properties.enabled()) {
        throw new IllegalStateException(
            "app.encryption.secret must be set when app.encryption.enabled is true");
      }
      this.secretKey = null;
      return;
    }
    byte[] decoded;
    try {
      decoded = Base64.getDecoder().decode(properties.secret().trim());
    } catch (IllegalArgumentException ex) {
      throw new IllegalStateException("app.encryption.secret must be valid Base64", ex);
    }
    if (decoded.length != KEY_BYTES) {
      throw new IllegalStateException(
          "app.encryption.secret must decode to exactly 32 bytes (256 bits)");
    }
    this.secretKey = new SecretKeySpec(decoded, ALGORITHM);
  }

  /**
   * Encrypts a UTF-8 plaintext string into a Base64-encoded AES-256-GCM payload.
   *
   * @param plaintext raw JSON or text payload
   * @return Base64-encoded {@code iv || ciphertext || tag}
   */
  public String encrypt(String plaintext) {
    SecretKey key = requireKey();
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
   * Decrypts a Base64-encoded AES-256-GCM payload back to UTF-8 plaintext.
   *
   * @param base64Payload Base64-encoded {@code iv || ciphertext || tag}
   * @return decrypted UTF-8 string
   */
  public String decrypt(String base64Payload) {
    SecretKey key = requireKey();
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
    byte[] iv = new byte[IV_BYTES];
    byte[] cipherText = new byte[combined.length - IV_BYTES];
    System.arraycopy(combined, 0, iv, 0, IV_BYTES);
    System.arraycopy(combined, IV_BYTES, cipherText, 0, cipherText.length);
    try {
      Cipher cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
      byte[] plainBytes = cipher.doFinal(cipherText);
      return new String(plainBytes, StandardCharsets.UTF_8);
    } catch (GeneralSecurityException ex) {
      throw new PayloadEncryptionException("Encrypted payload failed authentication", ex);
    }
  }

  /**
   * Returns the active AES key or throws if encryption was not configured.
   *
   * @return the secret key
   */
  private SecretKey requireKey() {
    if (secretKey == null) {
      throw new IllegalStateException("Encryption key is not configured");
    }
    return secretKey;
  }
}

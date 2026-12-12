package com.zepto.payment.gateway;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * HMAC-SHA256 signature checks used by Razorpay, compared in constant time with {@link
 * MessageDigest#isEqual} so the comparison does not leak how many characters matched.
 */
public final class SignatureVerifier {

  private static final String ALGORITHM = "HmacSHA256";

  /** Prevents instantiation. */
  private SignatureVerifier() {}

  /**
   * Computes the hex HMAC-SHA256 of a payload.
   *
   * @param payload signed data
   * @param secret shared secret
   * @return lower-case hex signature
   */
  public static String hmacSha256Hex(String payload, String secret) {
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
      return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
      throw new IllegalStateException("HmacSHA256 is required by the Java platform", ex);
    }
  }

  /**
   * Checks a signature in constant time.
   *
   * @param payload signed data
   * @param signature hex signature to check, may be {@code null}
   * @param secret shared secret
   * @return {@code true} if the signature matches
   */
  public static boolean matches(String payload, String signature, String secret) {
    if (payload == null || signature == null || secret == null) {
      return false;
    }
    byte[] expected = hmacSha256Hex(payload, secret).getBytes(StandardCharsets.US_ASCII);
    byte[] actual = signature.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII);
    return MessageDigest.isEqual(expected, actual);
  }
}

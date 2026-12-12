package com.zepto.payment.gateway;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import org.apache.commons.codec.digest.HmacAlgorithms;
import org.apache.commons.codec.digest.HmacUtils;

/**
 * HMAC-SHA256 signature checks used by Razorpay, compared in constant time with {@link
 * MessageDigest#isEqual} so the comparison does not leak how many characters matched.
 */
public final class SignatureVerifier {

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
    return new HmacUtils(HmacAlgorithms.HMAC_SHA_256, secret.getBytes(StandardCharsets.UTF_8))
        .hmacHex(payload.getBytes(StandardCharsets.UTF_8));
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

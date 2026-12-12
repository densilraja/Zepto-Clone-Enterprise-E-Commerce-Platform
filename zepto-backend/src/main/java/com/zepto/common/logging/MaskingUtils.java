package com.zepto.common.logging;

/**
 * Masks personal data before it is written to a log. Never log a raw email address or phone number;
 * pass it through these helpers.
 */
public final class MaskingUtils {

  private static final String MASK = "***";

  /** Prevents instantiation. */
  private MaskingUtils() {}

  /**
   * Masks an email address, keeping the first character of the local part and the domain, for
   * example {@code r***@example.com}.
   *
   * @param email the email, may be {@code null}
   * @return the masked email, or {@code null} when the input is {@code null}
   */
  public static String maskEmail(String email) {
    if (email == null) {
      return null;
    }
    int at = email.indexOf('@');
    if (at <= 0) {
      return MASK;
    }
    return email.charAt(0) + MASK + email.substring(at);
  }

  /**
   * Masks a phone number, keeping only the last two digits, for example {@code ********10}.
   *
   * @param phone the phone number, may be {@code null}
   * @return the masked phone number, or {@code null} when the input is {@code null}
   */
  public static String maskPhone(String phone) {
    if (phone == null) {
      return null;
    }
    int keep = Math.min(2, phone.length());
    return "*".repeat(phone.length() - keep) + phone.substring(phone.length() - keep);
  }
}

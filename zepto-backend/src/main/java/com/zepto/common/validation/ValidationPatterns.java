package com.zepto.common.validation;

/** Regular expressions and messages used by {@code @Pattern} constraints on request DTOs. */
public final class ValidationPatterns {

  /** Indian mobile number: 10 digits starting with 6-9. */
  public static final String PHONE = "^[6-9]\\d{9}$";

  /** Message for {@link #PHONE}. */
  public static final String PHONE_MESSAGE = "must be a 10-digit Indian mobile number";

  /** Indian postal PIN code: 6 digits, not starting with 0. */
  public static final String PINCODE = "^[1-9]\\d{5}$";

  /** Message for {@link #PINCODE}. */
  public static final String PINCODE_MESSAGE = "must be a 6-digit PIN code";

  /** GSTIN: 2-digit state code, PAN, entity number, 'Z' and a check character. */
  public static final String GSTIN = "^\\d{2}[A-Z]{5}\\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]$";

  /** Message for {@link #GSTIN}. */
  public static final String GSTIN_MESSAGE = "must be a valid 15-character GSTIN";

  /** PAN: five letters, four digits, one letter. */
  public static final String PAN = "^[A-Z]{5}\\d{4}[A-Z]$";

  /** Message for {@link #PAN}. */
  public static final String PAN_MESSAGE = "must be a valid 10-character PAN";

  /**
   * Password policy: 8 to 72 characters (the BCrypt limit) with at least one lower-case letter, one
   * upper-case letter, one digit and one symbol.
   */
  public static final String PASSWORD =
      "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,72}$";

  /** Message for {@link #PASSWORD}. */
  public static final String PASSWORD_MESSAGE =
      "must be 8-72 characters with upper and lower case letters, a digit and a symbol";

  /** Coupon code: 3 to 30 upper-case letters, digits, dashes or underscores. */
  public static final String COUPON_CODE = "^[A-Z0-9_-]{3,30}$";

  /** Message for {@link #COUPON_CODE}. */
  public static final String COUPON_CODE_MESSAGE =
      "must be 3-30 upper-case letters, digits, '-' or '_'";

  /** Prevents instantiation. */
  private ValidationPatterns() {}
}

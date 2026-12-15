package com.zepto.notification.template;

/**
 * The email templates under {@code classpath:templates/email}. Each file starts with a {@code
 * Subject:} line, then a blank line, then the body.
 */
public enum EmailTemplate {
  /** Order placed, waiting for payment. */
  ORDER_PLACED("order-placed"),
  /** Order status changed. */
  ORDER_STATUS_CHANGED("order-status-changed"),
  /** Vendor application approved. */
  VENDOR_APPROVED("vendor-approved"),
  /** Vendor application rejected. */
  VENDOR_REJECTED("vendor-rejected"),
  /** Vendor suspended. */
  VENDOR_SUSPENDED("vendor-suspended"),
  /** One-time password reset code. */
  PASSWORD_RESET_OTP("password-reset-otp");

  private final String fileName;

  /**
   * Binds a constant to its file.
   *
   * @param fileName file name without extension
   */
  EmailTemplate(String fileName) {
    this.fileName = fileName;
  }

  /**
   * Returns the classpath location of the template.
   *
   * @return the resource path
   */
  public String location() {
    return "templates/email/" + fileName + ".txt";
  }
}

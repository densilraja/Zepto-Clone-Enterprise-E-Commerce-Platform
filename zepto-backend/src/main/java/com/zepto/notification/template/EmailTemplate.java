package com.zepto.notification.template;

/**
 * The email templates under {@code classpath:templates/email}. Each plain-text file starts with a
 * {@code Subject:} line, then a blank line, then the body, and is paired with a matching HTML
 * fragment rendered inside {@code base-layout.html}.
 */
public enum EmailTemplate {
  /** Order placed, waiting for payment. */
  ORDER_PLACED("order-placed", "Order Confirmation", "Your Order Is Placed"),
  /** Payment verified or captured. */
  PAYMENT_SUCCESSFUL("payment-successful", "Payment Receipt", "Payment Successful"),
  /** Order status changed. */
  ORDER_STATUS_CHANGED("order-status-changed", "Order Update", "Order Status Updated"),
  /** Vendor application approved. */
  VENDOR_APPROVED("vendor-approved", "Seller Onboarding", "Seller Account Approved"),
  /** Vendor application rejected. */
  VENDOR_REJECTED("vendor-rejected", "Seller Onboarding", "Seller Application Update"),
  /** Vendor suspended. */
  VENDOR_SUSPENDED("vendor-suspended", "Account Notice", "Seller Account Suspended"),
  /** One-time password reset code. */
  PASSWORD_RESET_OTP("password-reset-otp", "Security Verification", "Reset Your Password");

  private final String fileName;
  private final String badge;
  private final String heading;

  /**
   * Binds a constant to its template files and HTML layout header metadata.
   *
   * @param fileName file name without extension
   * @param badge short pill label shown above the heading
   * @param heading main HTML email heading
   */
  EmailTemplate(String fileName, String badge, String heading) {
    this.fileName = fileName;
    this.badge = badge;
    this.heading = heading;
  }

  /**
   * Returns the classpath location of the plain-text template.
   *
   * @return the resource path
   */
  public String location() {
    return "templates/email/" + fileName + ".txt";
  }

  /**
   * Returns the classpath location of the HTML fragment template.
   *
   * @return the HTML resource path
   */
  public String htmlLocation() {
    return "templates/email/" + fileName + ".html";
  }

  /**
   * Returns the badge label displayed in the branded HTML layout.
   *
   * @return short category badge
   */
  public String badge() {
    return badge;
  }

  /**
   * Returns the heading displayed in the branded HTML layout.
   *
   * @return email heading
   */
  public String heading() {
    return heading;
  }
}

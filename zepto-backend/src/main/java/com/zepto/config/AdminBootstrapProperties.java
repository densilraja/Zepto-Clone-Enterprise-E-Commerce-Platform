package com.zepto.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Optional first-admin bootstrap ({@code app.admin-bootstrap.*}), fed by {@code
 * ADMIN_BOOTSTRAP_EMAIL} and {@code ADMIN_BOOTSTRAP_PASSWORD}. Nothing happens unless both are set.
 *
 * @param email email of the admin account to create
 * @param password initial password; must satisfy the password policy
 */
@ConfigurationProperties(prefix = "app.admin-bootstrap")
public record AdminBootstrapProperties(String email, String password) {

  /**
   * Tells whether both values are configured.
   *
   * @return {@code true} if bootstrap should run
   */
  public boolean isConfigured() {
    return email != null && !email.isBlank() && password != null && !password.isBlank();
  }

  /**
   * Hides the password from logs and error messages.
   *
   * @return a representation without the password
   */
  @Override
  public String toString() {
    return "AdminBootstrapProperties[email=" + email + ", password=****]";
  }
}

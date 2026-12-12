package com.zepto;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the Zepto quick-commerce backend.
 *
 * <p>The default in-memory user store is excluded because authentication is handled by the JWT
 * filter in {@code com.zepto.security}; leaving it on would log a generated password at start-up.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
@SuppressWarnings("checkstyle:HideUtilityClassConstructor") // Spring instantiates it
public class ZeptoBackendApplication {

  /**
   * Starts the Spring application context.
   *
   * @param args command-line arguments passed through to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(ZeptoBackendApplication.class, args);
  }
}

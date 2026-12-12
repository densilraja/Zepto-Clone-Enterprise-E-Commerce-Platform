package com.zepto.config;

import com.zepto.common.logging.MaskingUtils;
import com.zepto.common.validation.ValidationPatterns;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first administrator from {@link AdminBootstrapProperties}.
 *
 * <p>Runs only when both bootstrap variables are set and no administrator exists yet. A weak
 * password stops start-up instead of creating an insecure account. The password is never logged.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

  /** Placeholder phone number for the bootstrap account; the admin should update it. */
  static final String BOOTSTRAP_PHONE = "9000000000";

  private static final Pattern STRONG_PASSWORD = Pattern.compile(ValidationPatterns.PASSWORD);

  private final AdminBootstrapProperties properties;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;

  /**
   * Creates the admin account when configured.
   *
   * @param args application arguments (unused)
   */
  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (!properties.isConfigured()) {
      log.debug("Admin bootstrap not configured; skipping");
      return;
    }
    if (userRepository.existsByRole(UserRole.ADMIN)) {
      log.info("Admin bootstrap skipped: an administrator already exists");
      return;
    }
    if (!STRONG_PASSWORD.matcher(properties.password()).matches()) {
      throw new IllegalStateException(
          "ADMIN_BOOTSTRAP_PASSWORD " + ValidationPatterns.PASSWORD_MESSAGE);
    }
    String email = properties.email().trim().toLowerCase(Locale.ROOT);
    User admin =
        User.builder()
            .firstName("Platform")
            .lastName("Admin")
            .email(email)
            .passwordHash(passwordEncoder.encode(properties.password()))
            .phone(BOOTSTRAP_PHONE)
            .role(UserRole.ADMIN)
            .build();
    userRepository.save(admin);
    log.info("Admin bootstrap created administrator {}", MaskingUtils.maskEmail(email));
  }
}

package com.zepto.config;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Enables Spring Data JPA auditing for {@link com.zepto.common.entity.BaseEntity}: timestamps come
 * from the injected clock and the auditor is the authenticated user's email, or {@value
 * #SYSTEM_AUDITOR} for background jobs and anonymous requests.
 */
@Configuration
@EnableJpaAuditing(
    auditorAwareRef = "auditorAware",
    dateTimeProviderRef = "auditingDateTimeProvider")
public class JpaAuditingConfig {

  /** Auditor name used when no user is authenticated. */
  public static final String SYSTEM_AUDITOR = "system";

  /**
   * Resolves the current auditor from the security context.
   *
   * @return the auditor provider
   */
  @Bean
  public AuditorAware<String> auditorAware() {
    return () -> {
      Authentication auth = SecurityContextHolder.getContext().getAuthentication();
      if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
        return Optional.of(SYSTEM_AUDITOR);
      }
      return Optional.of(auth.getName());
    };
  }

  /**
   * Supplies audit timestamps from the application clock.
   *
   * @param clock application clock
   * @return the date-time provider
   */
  @Bean
  public DateTimeProvider auditingDateTimeProvider(Clock clock) {
    return () -> Optional.of(Instant.now(clock));
  }
}

package com.zepto.security;

import com.zepto.user.entity.UserRole;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * Security toggle, header, and API-docs exposure settings ({@code app.security.*}).
 *
 * @param enabled when {@code false}, disables JWT enforcement and injects a local bypass principal
 *     for manual API testing (e.g. Bruno). Defaults to {@code true}; never disable in production.
 * @param hstsEnabled send {@code Strict-Transport-Security}; enable in production behind HTTPS
 * @param apiDocsPublic allow anonymous access to Swagger UI and the OpenAPI document
 * @param bypassUserId default user id injected when {@code enabled=false}
 * @param bypassEmail default email injected when {@code enabled=false}
 * @param bypassRole default role injected when {@code enabled=false}
 */
@ConfigurationProperties(prefix = "app.security")
public record SecurityHeadersProperties(
    Boolean enabled,
    boolean hstsEnabled,
    boolean apiDocsPublic,
    Long bypassUserId,
    String bypassEmail,
    UserRole bypassRole) {

  /**
   * Normalizes defaults for optional bypass fields.
   *
   * @param enabled whether HTTP/method security is enforced (defaults to {@code true})
   * @param hstsEnabled whether HSTS is enabled
   * @param apiDocsPublic whether Swagger/OpenAPI docs are public
   * @param bypassUserId fallback user id when security is disabled
   * @param bypassEmail fallback email when security is disabled
   * @param bypassRole fallback role when security is disabled
   */
  @ConstructorBinding
  public SecurityHeadersProperties {
    enabled = enabled == null ? Boolean.TRUE : enabled;
    bypassUserId = bypassUserId == null ? Long.valueOf(1L) : bypassUserId;
    bypassEmail =
        (bypassEmail == null || bypassEmail.isBlank()) ? "admin@zepto.local" : bypassEmail.trim();
    bypassRole = bypassRole == null ? UserRole.ADMIN : bypassRole;
  }

  /**
   * Convenience constructor with security enabled.
   *
   * @param hstsEnabled whether HSTS is enabled
   * @param apiDocsPublic whether Swagger/OpenAPI docs are public
   */
  public SecurityHeadersProperties(boolean hstsEnabled, boolean apiDocsPublic) {
    this(Boolean.TRUE, hstsEnabled, apiDocsPublic, 1L, "admin@zepto.local", UserRole.ADMIN);
  }

  /**
   * Returns {@code true} when full JWT and role security is active.
   *
   * @return {@code true} unless explicitly set to {@code false}
   */
  public boolean isSecurityEnabled() {
    return Boolean.TRUE.equals(enabled);
  }
}

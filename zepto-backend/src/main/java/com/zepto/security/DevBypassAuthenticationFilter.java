package com.zepto.security;

import com.zepto.user.entity.UserRole;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Local-testing filter registered ONLY when {@code app.security.enabled=false}.
 *
 * <p>If no real JWT populated {@link SecurityContextHolder}, injects a dev {@link
 * AuthenticatedUser} so controllers reading {@code @CurrentUser} and {@code @PreAuthorize} work
 * smoothly in Bruno without tokens. Optional headers {@code X-Dev-User-Id} and {@code X-Dev-Role}
 * let testers impersonate any user id or role on a per-request basis.
 */
public class DevBypassAuthenticationFilter extends OncePerRequestFilter {

  /** Optional header to override the injected user id in local bypass mode. */
  public static final String DEV_USER_ID_HEADER = "X-Dev-User-Id";

  /** Optional header to override the injected role in local bypass mode. */
  public static final String DEV_ROLE_HEADER = "X-Dev-Role";

  private static final Collection<GrantedAuthority> ALL_ROLES =
      Arrays.stream(UserRole.values())
          .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r.name()))
          .toList();

  private final SecurityHeadersProperties properties;

  /**
   * Creates the local bypass filter.
   *
   * @param properties security configuration supplying fallback user id, email, and role
   */
  public DevBypassAuthenticationFilter(SecurityHeadersProperties properties) {
    this.properties = properties;
  }

  /** {@inheritDoc} */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (SecurityContextHolder.getContext().getAuthentication() == null) {
      Long userId = parseUserId(request.getHeader(DEV_USER_ID_HEADER), properties.bypassUserId());
      UserRole explicitRole = parseRole(request.getHeader(DEV_ROLE_HEADER));
      UserRole role = explicitRole != null ? explicitRole : properties.bypassRole();
      AuthenticatedUser principal = new AuthenticatedUser(userId, properties.bypassEmail(), role);
      Collection<GrantedAuthority> authorities =
          explicitRole != null ? principal.authorities() : ALL_ROLES;

      SecurityContext context = SecurityContextHolder.createEmptyContext();
      context.setAuthentication(
          UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities));
      SecurityContextHolder.setContext(context);
    }
    chain.doFilter(request, response);
  }

  /**
   * Parses an optional numeric user id header, falling back to the configured default.
   *
   * @param header raw header value
   * @param fallback default user id
   * @return resolved user id
   */
  private static Long parseUserId(String header, Long fallback) {
    if (header == null || header.isBlank()) {
      return fallback;
    }
    try {
      return Long.parseLong(header.trim());
    } catch (NumberFormatException ex) {
      return fallback;
    }
  }

  /**
   * Parses an optional role header into a {@link UserRole}.
   *
   * @param header raw header value
   * @return parsed role or {@code null} if absent/unrecognized
   */
  private static UserRole parseRole(String header) {
    if (header == null || header.isBlank()) {
      return null;
    }
    try {
      return UserRole.valueOf(header.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }
}

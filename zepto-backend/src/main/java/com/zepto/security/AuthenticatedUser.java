package com.zepto.security;

import com.zepto.user.entity.UserRole;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.AuthenticatedPrincipal;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * The authenticated caller, built from the claims of a verified access token. Controllers receive
 * it through {@link CurrentUser}; services take the {@link #id()} as an argument so that the
 * current user is always taken from the security context and never from the request body.
 *
 * @param id user id (token subject)
 * @param email login email, used as the auditing principal name
 * @param role the single role of the account
 */
public record AuthenticatedUser(Long id, String email, UserRole role)
    implements AuthenticatedPrincipal {

  /**
   * Returns the principal name used by Spring Security and JPA auditing.
   *
   * @return the email
   */
  @Override
  public String getName() {
    return email;
  }

  /**
   * Returns the granted authorities for the role, using the {@code ROLE_} prefix that {@code
   * hasRole} expects.
   *
   * @return a single authority
   */
  public Collection<GrantedAuthority> authorities() {
    return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
  }

  /**
   * Tells whether the caller is an administrator.
   *
   * @return {@code true} for {@link UserRole#ADMIN}
   */
  public boolean isAdmin() {
    return role == UserRole.ADMIN;
  }

  /**
   * Returns a representation without the email, so the record is safe to log.
   *
   * @return id and role only
   */
  @Override
  public String toString() {
    return "AuthenticatedUser[id=" + id + ", role=" + role + "]";
  }
}

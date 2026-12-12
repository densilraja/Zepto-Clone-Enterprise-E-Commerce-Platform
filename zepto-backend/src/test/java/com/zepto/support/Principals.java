package com.zepto.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import com.zepto.security.AuthenticatedUser;
import com.zepto.user.entity.UserRole;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Signed-in callers for controller tests. */
public final class Principals {

  /** Id of every test principal. */
  public static final long ID = 7L;

  private Principals() {}

  /**
   * Returns the principal of a role.
   *
   * @param role the role
   * @return the principal
   */
  public static AuthenticatedUser principal(UserRole role) {
    return new AuthenticatedUser(
        ID, role.name().toLowerCase(java.util.Locale.ROOT) + "@example.com", role);
  }

  /**
   * Authenticates a request as a user of the role.
   *
   * @param role the role
   * @return the request post-processor
   */
  public static RequestPostProcessor as(UserRole role) {
    AuthenticatedUser user = principal(role);
    return authentication(new UsernamePasswordAuthenticationToken(user, null, user.authorities()));
  }
}

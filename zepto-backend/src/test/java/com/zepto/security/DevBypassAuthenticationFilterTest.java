package com.zepto.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.zepto.user.entity.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Unit tests for {@link DevBypassAuthenticationFilter}. */
class DevBypassAuthenticationFilterTest {

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void injectsDefaultBypassPrincipalWithAllRolesWhenUnauthenticated() throws Exception {
    SecurityHeadersProperties props =
        new SecurityHeadersProperties(false, false, true, 7L, "dev@zepto.local", UserRole.ADMIN);
    DevBypassAuthenticationFilter filter = new DevBypassAuthenticationFilter(props);

    filter.doFilter(
        new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    assertThat(auth).isNotNull();
    assertThat(auth.getPrincipal())
        .isEqualTo(new AuthenticatedUser(7L, "dev@zepto.local", UserRole.ADMIN));
    assertThat(auth.getAuthorities())
        .extracting("authority")
        .containsExactlyInAnyOrder(
            "ROLE_USER", "ROLE_VENDOR", "ROLE_ADMIN", "ROLE_DELIVERY_PARTNER");
  }

  @Test
  void respectsDevUserIdAndRoleHeaders() throws Exception {
    SecurityHeadersProperties props =
        new SecurityHeadersProperties(false, false, true, 1L, "admin@zepto.local", UserRole.ADMIN);
    DevBypassAuthenticationFilter filter = new DevBypassAuthenticationFilter(props);
    MockHttpServletRequest req = new MockHttpServletRequest();
    req.addHeader(DevBypassAuthenticationFilter.DEV_USER_ID_HEADER, "42");
    req.addHeader(DevBypassAuthenticationFilter.DEV_ROLE_HEADER, "USER");

    filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    assertThat(auth.getPrincipal())
        .isEqualTo(new AuthenticatedUser(42L, "admin@zepto.local", UserRole.USER));
    assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
  }

  @Test
  void doesNotOverwriteExistingJwtAuthentication() throws Exception {
    AuthenticatedUser existing = new AuthenticatedUser(99L, "real@zepto.local", UserRole.VENDOR);
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                existing, null, existing.authorities()));

    SecurityHeadersProperties props =
        new SecurityHeadersProperties(false, false, true, 1L, "admin@zepto.local", UserRole.ADMIN);
    DevBypassAuthenticationFilter filter = new DevBypassAuthenticationFilter(props);

    filter.doFilter(
        new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

    assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal())
        .isEqualTo(existing);
  }
}

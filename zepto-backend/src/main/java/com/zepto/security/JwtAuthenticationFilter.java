package com.zepto.security;

import com.zepto.common.logging.MdcKeys;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates requests that carry {@code Authorization: Bearer <token>}.
 *
 * <p>A valid token populates the security context and the {@code userId} MDC entry. An invalid or
 * expired token never causes a 500: the filter records the reason in a request attribute, leaves
 * the request anonymous, and the {@link RestAuthenticationEntryPoint} answers 401 if the endpoint
 * requires authentication. Requests without the header pass through untouched.
 *
 * <p>Not a Spring bean on purpose: it is created by {@link SecurityConfig} so that it only runs
 * inside the security filter chain.
 */
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

  /** Request attribute holding the reason a token was rejected. */
  public static final String AUTH_ERROR_ATTRIBUTE = "zepto.auth.error";

  private static final String BEARER_PREFIX = "Bearer ";

  private final JwtService jwtService;

  /**
   * Creates the filter.
   *
   * @param jwtService token verifier
   */
  public JwtAuthenticationFilter(JwtService jwtService) {
    this.jwtService = jwtService;
  }

  /**
   * Verifies the bearer token, if present, and continues the chain.
   *
   * @param request current request
   * @param response current response
   * @param chain remaining filters
   * @throws ServletException if a later filter fails
   * @throws IOException if writing the response fails
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header != null && header.startsWith(BEARER_PREFIX)) {
      authenticate(header.substring(BEARER_PREFIX.length()).trim(), request);
    }
    chain.doFilter(request, response);
  }

  /**
   * Parses the token and stores the authentication, or records why it was rejected.
   *
   * @param token compact JWT
   * @param request current request
   */
  private void authenticate(String token, HttpServletRequest request) {
    try {
      AuthenticatedUser user = jwtService.parseAccessToken(token);
      UsernamePasswordAuthenticationToken authentication =
          UsernamePasswordAuthenticationToken.authenticated(user, null, user.authorities());
      authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
      SecurityContext context = SecurityContextHolder.createEmptyContext();
      context.setAuthentication(authentication);
      SecurityContextHolder.setContext(context);
      MDC.put(MdcKeys.USER_ID, String.valueOf(user.id()));
    } catch (JwtException | IllegalArgumentException ex) {
      log.debug("Rejected access token: {}", ex.getClass().getSimpleName());
      request.setAttribute(AUTH_ERROR_ATTRIBUTE, "Access token is invalid or expired");
    }
  }
}

package com.zepto.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.web.ProblemDetailFactory;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Per-client rate limiting for sensitive endpoints (login, registration, password reset, token
 * refresh, order placement, and payments). Clients are identified by remote address; behind a
 * reverse proxy, {@code server.forward-headers-strategy} resolves the real client IP.
 *
 * <p>Uses {@link RedisRateLimitStore} when {@code app.rate-limit.redis-enabled=true} for
 * multi-instance consistency, with automatic fail-open fallback to {@link InMemoryRateLimitStore}.
 */
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

  private final RateLimitProperties properties;
  private final ProblemDetailFactory problems;
  private final ObjectMapper objectMapper;
  private final RateLimitStore store;
  private final AntPathMatcher matcher = new AntPathMatcher();

  /**
   * Creates the filter with a local in-memory {@link InMemoryRateLimitStore}.
   *
   * @param properties rules and limits
   * @param problems problem detail factory for 429 responses
   * @param objectMapper JSON writer
   */
  public RateLimitFilter(
      RateLimitProperties properties, ProblemDetailFactory problems, ObjectMapper objectMapper) {
    this(
        properties,
        problems,
        objectMapper,
        new InMemoryRateLimitStore(properties.maxTrackedClients()));
  }

  /**
   * Creates the filter with a custom {@link RateLimitStore} (e.g., {@link RedisRateLimitStore}).
   *
   * @param properties rules and limits
   * @param problems problem detail factory for 429 responses
   * @param objectMapper JSON writer
   * @param store rate-limit storage backend
   */
  public RateLimitFilter(
      RateLimitProperties properties,
      ProblemDetailFactory problems,
      ObjectMapper objectMapper,
      RateLimitStore store) {
    this.properties = properties;
    this.problems = problems;
    this.objectMapper = objectMapper;
    this.store = store;
  }

  /**
   * Consumes a token for matching requests and rejects the request with 429 when none is left.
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
    Optional<RateLimitProperties.Rule> rule =
        properties.enabled() ? match(request) : Optional.empty();
    if (rule.isEmpty()) {
      chain.doFilter(request, response);
      return;
    }
    String key = rule.get().name() + ':' + request.getRemoteAddr();
    RateLimitDecision decision = store.tryConsume(key, rule.get());
    if (decision.allowed()) {
      response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remaining()));
      chain.doFilter(request, response);
      return;
    }
    reject(request, response, decision.retryAfterSeconds());
  }

  /**
   * Finds the first rule matching the request method and path.
   *
   * @param request current request
   * @return the rule, if any
   */
  private Optional<RateLimitProperties.Rule> match(HttpServletRequest request) {
    String path = request.getRequestURI();
    return properties.rules().stream()
        .filter(r -> r.method().equalsIgnoreCase(request.getMethod()))
        .filter(r -> matcher.match(r.pathPattern(), path))
        .findFirst();
  }

  /**
   * Writes the 429 problem response with a {@code Retry-After} header.
   *
   * @param request current request
   * @param response current response
   * @param retryAfter seconds until the next request may succeed
   * @throws IOException if writing fails
   */
  private void reject(HttpServletRequest request, HttpServletResponse response, long retryAfter)
      throws IOException {
    log.warn("Rate limit exceeded on {}", request.getRequestURI());
    response.setStatus(ErrorCode.RATE_LIMITED.getStatus().value());
    response.setHeader("Retry-After", String.valueOf(retryAfter));
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    objectMapper.writeValue(
        response.getOutputStream(),
        problems.create(
            ErrorCode.RATE_LIMITED,
            "Too many requests; retry after " + retryAfter + " second(s)",
            request.getRequestURI()));
  }
}

package com.zepto.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.web.ProblemDetailFactory;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Per-client token-bucket rate limiting (Bucket4j) for login, registration, token refresh and
 * payment endpoints. Clients are identified by remote address; behind a reverse proxy, {@code
 * server.forward-headers-strategy} makes that the real client address.
 *
 * <p>Buckets live in memory in a bounded LRU map. For several instances, swap in a distributed
 * Bucket4j backend (Redis); see ADR 0006.
 */
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

  private final RateLimitProperties properties;
  private final ProblemDetailFactory problems;
  private final ObjectMapper objectMapper;
  private final AntPathMatcher matcher = new AntPathMatcher();
  private final Map<String, Bucket> buckets;

  /**
   * Creates the filter.
   *
   * @param properties rules and limits
   * @param problems problem detail factory for 429 responses
   * @param objectMapper JSON writer
   */
  public RateLimitFilter(
      RateLimitProperties properties, ProblemDetailFactory problems, ObjectMapper objectMapper) {
    this.properties = properties;
    this.problems = problems;
    this.objectMapper = objectMapper;
    this.buckets = Collections.synchronizedMap(new BoundedMap(properties.maxTrackedClients()));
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
    Bucket bucket = buckets.computeIfAbsent(key, k -> newBucket(rule.get()));
    ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
    if (probe.isConsumed()) {
      response.setHeader("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));
      chain.doFilter(request, response);
      return;
    }
    reject(request, response, probe);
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
   * @param probe result of the failed consumption
   * @throws IOException if writing fails
   */
  private void reject(
      HttpServletRequest request, HttpServletResponse response, ConsumptionProbe probe)
      throws IOException {
    long retryAfter = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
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

  /**
   * Creates a bucket that refills the full capacity once per period.
   *
   * @param rule the rule
   * @return a new bucket
   */
  private static Bucket newBucket(RateLimitProperties.Rule rule) {
    return Bucket.builder()
        .addLimit(
            Bandwidth.builder()
                .capacity(rule.capacity())
                .refillGreedy(rule.capacity(), rule.period())
                .build())
        .build();
  }

  /** Insertion-ordered map that evicts its oldest entry above a maximum size. */
  private static final class BoundedMap extends LinkedHashMap<String, Bucket> {

    private static final long serialVersionUID = 1L;

    /** Maximum number of entries. */
    private final int maxEntries;

    /**
     * Creates the map.
     *
     * @param maxEntries maximum number of entries
     */
    BoundedMap(int maxEntries) {
      super(16, 0.75f, true);
      this.maxEntries = maxEntries;
    }

    /**
     * Evicts the least recently used entry when the map is full.
     *
     * @param eldest least recently used entry
     * @return {@code true} to evict it
     */
    @Override
    protected boolean removeEldestEntry(Map.Entry<String, Bucket> eldest) {
      return size() > maxEntries;
    }
  }
}

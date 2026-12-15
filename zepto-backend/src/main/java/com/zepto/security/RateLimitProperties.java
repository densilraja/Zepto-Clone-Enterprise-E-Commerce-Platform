package com.zepto.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.validation.annotation.Validated;

/**
 * Rate limits for sensitive endpoints ({@code app.rate-limit.*}).
 *
 * @param enabled whether rate limiting is active
 * @param redisEnabled whether to store counters in Redis for multi-instance deployments
 * @param maxTrackedClients upper bound of client buckets kept in memory
 * @param rules ordered rules; the first matching rule applies
 */
@Validated
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
    boolean enabled,
    boolean redisEnabled,
    @Positive int maxTrackedClients,
    @Valid List<Rule> rules) {

  /**
   * Creates the properties with an immutable copy of the rules.
   *
   * @param enabled whether rate limiting is active
   * @param redisEnabled whether Redis-backed rate limiting is enabled
   * @param maxTrackedClients upper bound of client buckets kept in memory
   * @param rules ordered rules; the first matching rule applies
   */
  @ConstructorBinding
  public RateLimitProperties {
    rules = rules == null ? List.of() : List.copyOf(rules);
  }

  /**
   * Convenience constructor for in-memory rate-limit configurations.
   *
   * @param enabled whether rate limiting is active
   * @param maxTrackedClients upper bound of client buckets kept in memory
   * @param rules ordered rules; the first matching rule applies
   */
  public RateLimitProperties(boolean enabled, int maxTrackedClients, List<Rule> rules) {
    this(enabled, false, maxTrackedClients, rules);
  }

  /**
   * One rate-limit rule.
   *
   * @param name identifier used in logs and bucket keys
   * @param method HTTP method the rule applies to
   * @param pathPattern Ant-style path pattern
   * @param capacity requests allowed per period
   * @param period refill period
   */
  public record Rule(
      @NotBlank String name,
      @NotBlank String method,
      @NotBlank String pathPattern,
      @Positive int capacity,
      @NotNull Duration period) {}
}

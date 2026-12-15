package com.zepto.security;

import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * Distributed {@link RateLimitStore} backed by Redis using an atomic Lua script.
 *
 * <p>The script atomically increments the per-client window counter, sets its TTL on the first hit,
 * and returns {@code {count, pttlMs}} in a single Redis round-trip so multiple backend instances
 * share one consistent rate limit. If Redis is temporarily unreachable, the store fails over to the
 * local {@link InMemoryRateLimitStore}.
 */
@Slf4j
public class RedisRateLimitStore implements RateLimitStore {

  private static final String KEY_PREFIX = "zepto:ratelimit:";

  private static final DefaultRedisScript<List> CONSUME_SCRIPT =
      new DefaultRedisScript<>(
          """
          local current = redis.call('INCR', KEYS[1])
          if current == 1 then
            redis.call('PEXPIRE', KEYS[1], ARGV[1])
          end
          local ttl = redis.call('PTTL', KEYS[1])
          return {current, ttl}
          """,
          List.class);

  private final StringRedisTemplate redisTemplate;
  private final RateLimitStore fallback;

  /**
   * Creates a Redis-backed rate-limit store with a local fail-open fallback.
   *
   * @param redisTemplate Spring Redis string template
   * @param fallback local store used if Redis throws a connection error
   */
  public RedisRateLimitStore(StringRedisTemplate redisTemplate, RateLimitStore fallback) {
    this.redisTemplate = redisTemplate;
    this.fallback = fallback;
  }

  /** {@inheritDoc} */
  @Override
  public RateLimitDecision tryConsume(String key, RateLimitProperties.Rule rule) {
    long windowMs = Math.max(1000L, rule.period().toMillis());
    try {
      @SuppressWarnings("unchecked")
      List<Long> result =
          (List<Long>)
              redisTemplate.execute(
                  CONSUME_SCRIPT, List.of(KEY_PREFIX + key), String.valueOf(windowMs));
      if (result == null || result.size() < 2) {
        return fallback.tryConsume(key, rule);
      }
      long current = result.get(0);
      long pttlMs = Math.max(1000L, result.get(1));
      if (current <= rule.capacity()) {
        return new RateLimitDecision(true, rule.capacity() - current, 0);
      }
      long retryAfter = Math.max(1L, (pttlMs + 999L) / 1000L);
      return new RateLimitDecision(false, 0, retryAfter);
    } catch (RuntimeException ex) {
      log.warn(
          "Redis rate-limit check failed for {} — falling back to local store: {}",
          key,
          ex.getMessage());
      return fallback.tryConsume(key, rule);
    }
  }
}

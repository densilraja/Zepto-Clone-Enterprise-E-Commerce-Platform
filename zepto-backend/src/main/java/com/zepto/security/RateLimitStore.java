package com.zepto.security;

/** Storage backend for per-client rate limiting (in-memory Bucket4j or distributed Redis). */
public interface RateLimitStore {

  /**
   * Attempts to consume one request token for the given client key under the matched rule.
   *
   * @param key unique bucket key (typically {@code ruleName:clientIp})
   * @param rule matched rate-limit rule
   * @return decision indicating whether the request is allowed and remaining quota
   */
  RateLimitDecision tryConsume(String key, RateLimitProperties.Rule rule);
}

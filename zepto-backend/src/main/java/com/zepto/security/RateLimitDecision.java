package com.zepto.security;

/**
 * Outcome of a single rate-limit check.
 *
 * @param allowed whether the request may proceed
 * @param remaining tokens remaining in the current window
 * @param retryAfterSeconds seconds to wait before retrying when {@code allowed} is {@code false}
 */
public record RateLimitDecision(boolean allowed, long remaining, long retryAfterSeconds) {}

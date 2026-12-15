package com.zepto.security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Local JVM {@link RateLimitStore} backed by Bucket4j in a bounded LRU map. */
public class InMemoryRateLimitStore implements RateLimitStore {

  private final Map<String, Bucket> buckets;

  /**
   * Creates an in-memory store bounded to {@code maxTrackedClients} entries.
   *
   * @param maxTrackedClients maximum number of tracked client buckets
   */
  public InMemoryRateLimitStore(int maxTrackedClients) {
    this.buckets = Collections.synchronizedMap(new BoundedMap(maxTrackedClients));
  }

  /** {@inheritDoc} */
  @Override
  public RateLimitDecision tryConsume(String key, RateLimitProperties.Rule rule) {
    Bucket bucket = buckets.computeIfAbsent(key, k -> newBucket(rule));
    ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
    if (probe.isConsumed()) {
      return new RateLimitDecision(true, probe.getRemainingTokens(), 0);
    }
    long retryAfter = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
    return new RateLimitDecision(false, 0, retryAfter);
  }

  /**
   * Builds a Bucket4j token bucket for a rule.
   *
   * @param rule rate-limit rule
   * @return new bucket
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

  /** Insertion-ordered LRU map bounded to a maximum entry count. */
  private static final class BoundedMap extends LinkedHashMap<String, Bucket> {

    private static final long serialVersionUID = 1L;
    private final int maxEntries;

    /**
     * Creates the bounded map.
     *
     * @param maxEntries maximum number of entries
     */
    BoundedMap(int maxEntries) {
      super(16, 0.75f, true);
      this.maxEntries = maxEntries;
    }

    /** {@inheritDoc} */
    @Override
    protected boolean removeEldestEntry(Map.Entry<String, Bucket> eldest) {
      return size() > maxEntries;
    }
  }
}

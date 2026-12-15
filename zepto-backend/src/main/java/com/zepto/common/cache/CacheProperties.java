package com.zepto.common.cache;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Caching settings ({@code app.cache.*}).
 *
 * @param redisEnabled when {@code true}, uses Redis as the backing store; otherwise falls back to
 *     an in-memory map cache
 * @param categoriesTtl time-to-live for category cache entries
 * @param productsTtl time-to-live for product cache entries
 */
@ConfigurationProperties(prefix = "app.cache")
public record CacheProperties(boolean redisEnabled, Duration categoriesTtl, Duration productsTtl) {

  /**
   * Applies sensible default TTLs if omitted.
   *
   * @param redisEnabled whether Redis caching is enabled
   * @param categoriesTtl category TTL
   * @param productsTtl product TTL
   */
  public CacheProperties {
    categoriesTtl = categoriesTtl == null ? Duration.ofMinutes(10) : categoriesTtl;
    productsTtl = productsTtl == null ? Duration.ofMinutes(5) : productsTtl;
  }
}

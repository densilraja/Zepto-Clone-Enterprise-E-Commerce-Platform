package com.zepto.common.cache;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

/**
 * Configures Spring Cache with Redis (when {@code app.cache.redis-enabled=true}) or a local {@link
 * ConcurrentMapCacheManager} fallback.
 *
 * <p>A fail-open {@link CacheErrorHandler} ensures a temporary Redis outage logs a warning and
 * falls back to MySQL rather than failing customer requests.
 */
@Slf4j
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

  /**
   * Builds the application {@link CacheManager}.
   *
   * @param properties cache TTL and backend settings
   * @param connectionFactoryProvider optional Redis connection factory
   * @return Redis cache manager when enabled, otherwise an in-memory cache manager
   */
  @Bean
  public CacheManager cacheManager(
      CacheProperties properties,
      ObjectProvider<RedisConnectionFactory> connectionFactoryProvider) {
    RedisConnectionFactory connectionFactory = connectionFactoryProvider.getIfAvailable();
    if (!properties.redisEnabled() || connectionFactory == null) {
      log.info("Initializing local in-memory CacheManager (Redis cache disabled)");
      return new ConcurrentMapCacheManager(
          CacheNames.CATEGORIES_VISIBLE, CacheNames.CATEGORY_BY_ID, CacheNames.PRODUCT_BY_ID);
    }

    ObjectMapper redisMapper = new ObjectMapper();
    redisMapper.registerModule(new JavaTimeModule());
    redisMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    redisMapper.activateDefaultTyping(
        LaissezFaireSubTypeValidator.instance,
        ObjectMapper.DefaultTyping.EVERYTHING,
        JsonTypeInfo.As.PROPERTY);

    RedisCacheConfiguration baseConfig =
        RedisCacheConfiguration.defaultCacheConfig()
            .disableCachingNullValues()
            .prefixCacheNameWith("zepto:")
            .serializeValuesWith(
                RedisSerializationContext.SerializationPair.fromSerializer(
                    new GenericJackson2JsonRedisSerializer(redisMapper)));

    Map<String, RedisCacheConfiguration> perCache =
        Map.of(
            CacheNames.CATEGORIES_VISIBLE, baseConfig.entryTtl(properties.categoriesTtl()),
            CacheNames.CATEGORY_BY_ID, baseConfig.entryTtl(properties.categoriesTtl()),
            CacheNames.PRODUCT_BY_ID, baseConfig.entryTtl(properties.productsTtl()));

    log.info(
        "Initializing Redis CacheManager (categoriesTtl={}, productsTtl={})",
        properties.categoriesTtl(),
        properties.productsTtl());
    return RedisCacheManager.builder(connectionFactory)
        .cacheDefaults(baseConfig.entryTtl(properties.productsTtl()))
        .withInitialCacheConfigurations(perCache)
        .build();
  }

  /**
   * Fail-open cache error handler so Redis blips degrade gracefully to direct database reads.
   *
   * @return resilient cache error handler
   */
  @Override
  public CacheErrorHandler errorHandler() {
    return new CacheErrorHandler() {
      @Override
      public void handleCacheGetError(RuntimeException ex, Cache cache, Object key) {
        log.warn(
            "Cache GET failed for {}:{} — falling back to DB: {}",
            cache.getName(),
            key,
            ex.getMessage());
      }

      @Override
      public void handleCachePutError(RuntimeException ex, Cache cache, Object key, Object value) {
        log.warn(
            "Cache PUT failed for {}:{} — ignoring: {}", cache.getName(), key, ex.getMessage());
      }

      @Override
      public void handleCacheEvictError(RuntimeException ex, Cache cache, Object key) {
        log.warn(
            "Cache EVICT failed for {}:{} — ignoring: {}", cache.getName(), key, ex.getMessage());
      }

      @Override
      public void handleCacheClearError(RuntimeException ex, Cache cache) {
        log.warn("Cache CLEAR failed for {} — ignoring: {}", cache.getName(), ex.getMessage());
      }
    };
  }
}

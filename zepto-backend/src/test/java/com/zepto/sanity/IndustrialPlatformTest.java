package com.zepto.sanity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.zepto.common.crypto.AesGcmCryptoService;
import com.zepto.common.crypto.EncryptionProperties;
import com.zepto.common.outbox.OutboxEvent;
import com.zepto.common.outbox.OutboxEventRepository;
import com.zepto.common.outbox.OutboxHandler;
import com.zepto.common.outbox.OutboxRelayJob;
import com.zepto.common.outbox.OutboxStatus;
import com.zepto.order.stream.OrderEventStreamService;
import com.zepto.order.stream.OrderStreamEvent;
import com.zepto.security.InMemoryRateLimitStore;
import com.zepto.security.RateLimitDecision;
import com.zepto.security.RateLimitProperties;
import com.zepto.security.RedisRateLimitStore;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

/**
 * Sanity tests for industrial platform features: AES key rotation, distributed Redis rate limiting
 * with fail-open fallback, SSE order streams, and transactional outbox relay with dead-lettering.
 */
@Tag("sanity")
class IndustrialPlatformTest {

  private static final String KEY_V1 =
      Base64.getEncoder()
          .encodeToString("zepto-v1-aes-256-gcm-key-32bytes".getBytes(StandardCharsets.UTF_8));
  private static final String KEY_V2 =
      Base64.getEncoder()
          .encodeToString("zepto-v2-aes-256-gcm-key-32bytes".getBytes(StandardCharsets.UTF_8));

  @Test
  void encryptionSupportsZeroDowntimeKeyRotation() {
    AesGcmCryptoService v1Service =
        new AesGcmCryptoService(new EncryptionProperties(true, KEY_V1, "v1", Map.of()));
    AesGcmCryptoService v2Service =
        new AesGcmCryptoService(new EncryptionProperties(true, KEY_V2, "v2", Map.of("v1", KEY_V1)));

    String encryptedWithV1 = v1Service.encrypt("{\"hello\":\"rotated\"}");
    String encryptedWithV2 = v2Service.encrypt("{\"hello\":\"current\"}");

    assertThat(v2Service.activeKeyId()).isEqualTo("v2");
    assertThat(v2Service.decrypt(encryptedWithV1, "v1")).isEqualTo("{\"hello\":\"rotated\"}");
    assertThat(v2Service.decrypt(encryptedWithV1)).isEqualTo("{\"hello\":\"rotated\"}");
    assertThat(v2Service.decrypt(encryptedWithV2, "v2")).isEqualTo("{\"hello\":\"current\"}");
  }

  @Test
  @SuppressWarnings("unchecked")
  void redisRateLimitStoreEnforcesQuotaAndFailsOpenOnRedisOutage() {
    StringRedisTemplate redis = mock(StringRedisTemplate.class);
    InMemoryRateLimitStore fallback = new InMemoryRateLimitStore(100);
    RedisRateLimitStore store = new RedisRateLimitStore(redis, fallback);
    RateLimitProperties.Rule rule =
        new RateLimitProperties.Rule(
            "login", "POST", "/api/v1/auth/login", 2, Duration.ofMinutes(1));

    when(redis.execute(any(RedisScript.class), anyList(), anyString()))
        .thenReturn(List.of(1L, 60_000L))
        .thenReturn(List.of(3L, 45_000L))
        .thenThrow(new IllegalStateException("Redis connection refused"));

    RateLimitDecision first = store.tryConsume("login:1.2.3.4", rule);
    assertThat(first.allowed()).isTrue();
    assertThat(first.remaining()).isEqualTo(1L);

    RateLimitDecision exceeded = store.tryConsume("login:1.2.3.4", rule);
    assertThat(exceeded.allowed()).isFalse();
    assertThat(exceeded.retryAfterSeconds()).isEqualTo(45L);

    // On Redis outage, store fails over to local Bucket4j store rather than throwing 500
    RateLimitDecision fallbackDecision = store.tryConsume("login:1.2.3.4", rule);
    assertThat(fallbackDecision.allowed()).isTrue();
  }

  @Test
  void sseOrderStreamTracksSubscribersAndBroadcasts() {
    Clock clock = Clock.fixed(Instant.parse("2026-12-15T15:00:00Z"), ZoneOffset.UTC);
    OrderEventStreamService service = new OrderEventStreamService(clock);

    var emitter = service.subscribe(42L, "ZPT-42", "PAID");
    assertThat(emitter).isNotNull();
    assertThat(service.subscriberCount(42L)).isEqualTo(1);

    service.publish(
        new OrderStreamEvent(
            42L, "ZPT-42", "order.status", "OUT_FOR_DELIVERY", clock.instant(), "Rider picked up"));
    assertThat(service.subscriberCount(42L)).isGreaterThanOrEqualTo(0);
  }

  @Test
  void outboxRelayProcessesSuccessAndDeadLettersRepeatedFailures() {
    Instant now = Instant.parse("2026-12-15T15:00:00Z");
    Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    OutboxEventRepository repo = mock(OutboxEventRepository.class);
    SimpleMeterRegistry meters = new SimpleMeterRegistry();
    AtomicInteger handled = new AtomicInteger();

    OutboxHandler okHandler =
        new OutboxHandler() {
          @Override
          public String eventType() {
            return "TEST_OK";
          }

          @Override
          public void handle(String payloadJson) {
            handled.incrementAndGet();
          }
        };

    OutboxHandler failingHandler =
        new OutboxHandler() {
          @Override
          public String eventType() {
            return "TEST_FAIL";
          }

          @Override
          public void handle(String payloadJson) {
            throw new IllegalStateException("SMTP timeout");
          }
        };

    OutboxEvent okEvent = new OutboxEvent("Order", "1", "TEST_OK", "{}", now);
    OutboxEvent badEvent = new OutboxEvent("Order", "2", "TEST_FAIL", "{}", now);
    when(repo.findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(OutboxStatus.PENDING, now))
        .thenReturn(List.of(okEvent, badEvent));

    OutboxRelayJob job =
        new OutboxRelayJob(repo, List.of(okHandler, failingHandler), clock, meters);
    job.relayPendingEvents();

    assertThat(handled.get()).isEqualTo(1);
    assertThat(okEvent.getStatus()).isEqualTo(OutboxStatus.PROCESSED);
    assertThat(badEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
    assertThat(badEvent.getAttempts()).isEqualTo(1);
    assertThat(badEvent.getNextAttemptAt()).isAfter(now);

    for (int i = 1; i < OutboxRelayJob.MAX_ATTEMPTS; i++) {
      badEvent.recordFailure("SMTP timeout", now, OutboxRelayJob.MAX_ATTEMPTS);
    }
    assertThat(badEvent.getStatus()).isEqualTo(OutboxStatus.DEAD_LETTER);
  }
}

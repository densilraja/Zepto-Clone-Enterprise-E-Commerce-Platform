package com.zepto.common.outbox;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Scheduled poller that relays pending {@link OutboxEvent} rows to registered {@link OutboxHandler}
 * beans with exponential backoff and dead-lettering after repeated failures.
 */
@Slf4j
@Component
@ConditionalOnProperty(
    prefix = "app.scheduling",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class OutboxRelayJob {

  /** Maximum delivery attempts before an event is moved to {@link OutboxStatus#DEAD_LETTER}. */
  public static final int MAX_ATTEMPTS = 5;

  private final OutboxEventRepository repository;
  private final Map<String, OutboxHandler> handlers;
  private final Clock clock;
  private final Counter processedCounter;
  private final Counter deadLetterCounter;

  /**
   * Creates the relay job with all registered {@link OutboxHandler} beans.
   *
   * @param repository outbox repository
   * @param handlerList all available handlers
   * @param clock UTC clock
   * @param meterRegistry metrics registry
   */
  public OutboxRelayJob(
      OutboxEventRepository repository,
      List<OutboxHandler> handlerList,
      Clock clock,
      MeterRegistry meterRegistry) {
    this.repository = repository;
    this.handlers =
        handlerList.stream()
            .collect(Collectors.toMap(OutboxHandler::eventType, Function.identity()));
    this.clock = clock;
    this.processedCounter = meterRegistry.counter("zepto.outbox.processed");
    this.deadLetterCounter = meterRegistry.counter("zepto.outbox.dead_letter");
  }

  /** Polls and processes up to 50 due pending outbox events. */
  @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:5000}")
  @Transactional
  public void relayPendingEvents() {
    List<OutboxEvent> due =
        repository.findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(
            OutboxStatus.PENDING, clock.instant());
    for (OutboxEvent event : due) {
      processOne(event);
    }
  }

  /**
   * Dispatches a single outbox event and updates its lifecycle state.
   *
   * @param event due event
   */
  void processOne(OutboxEvent event) {
    OutboxHandler handler = handlers.get(event.getEventType());
    if (handler == null) {
      log.error("No OutboxHandler registered for eventType={}", event.getEventType());
      event.recordFailure(
          "No OutboxHandler registered for " + event.getEventType(), clock.instant(), MAX_ATTEMPTS);
      if (event.getStatus() == OutboxStatus.DEAD_LETTER) {
        deadLetterCounter.increment();
      }
      return;
    }
    try {
      handler.handle(event.getPayload());
      event.markProcessed(clock.instant());
      processedCounter.increment();
    } catch (RuntimeException ex) {
      log.warn(
          "Outbox event {} ({}) failed on attempt {}: {}",
          event.getId(),
          event.getEventType(),
          event.getAttempts() + 1,
          ex.getMessage());
      event.recordFailure(ex.getMessage(), clock.instant(), MAX_ATTEMPTS);
      if (event.getStatus() == OutboxStatus.DEAD_LETTER) {
        deadLetterCounter.increment();
      }
    }
  }
}

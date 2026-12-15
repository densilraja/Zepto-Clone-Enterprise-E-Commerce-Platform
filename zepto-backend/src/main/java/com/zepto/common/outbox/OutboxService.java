package com.zepto.common.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enqueues {@link OutboxEvent} rows inside the active business transaction so state changes and
 * outgoing events commit atomically.
 */
@Service
@RequiredArgsConstructor
public class OutboxService {

  private final OutboxEventRepository repository;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  /**
   * Serializes {@code payload} to JSON and persists a pending {@link OutboxEvent}.
   *
   * @param aggregateType entity type (e.g. {@code Order})
   * @param aggregateId entity id
   * @param eventType event type matching an {@link OutboxHandler}
   * @param payload JSON-serializable event data
   * @return saved outbox event
   */
  @Transactional(propagation = Propagation.REQUIRED)
  public OutboxEvent enqueue(
      String aggregateType, String aggregateId, String eventType, Object payload) {
    try {
      String json = objectMapper.writeValueAsString(payload);
      return repository.save(
          new OutboxEvent(aggregateType, aggregateId, eventType, json, clock.instant()));
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Failed to serialize outbox payload for " + eventType, ex);
    }
  }
}

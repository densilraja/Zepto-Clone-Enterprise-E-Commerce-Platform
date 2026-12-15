package com.zepto.common.outbox;

/** Strategy interface implemented by consumers of {@link OutboxEvent} messages. */
public interface OutboxHandler {

  /**
   * Returns the unique event type key handled by this consumer.
   *
   * @return event type identifier
   */
  String eventType();

  /**
   * Processes one persisted JSON payload. Throwing an exception triggers retry with backoff.
   *
   * @param payloadJson JSON payload stored in {@code outbox_events.payload}
   */
  void handle(String payloadJson);
}

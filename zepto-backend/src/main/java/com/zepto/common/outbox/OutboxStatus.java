package com.zepto.common.outbox;

/** Lifecycle state of a persisted {@link OutboxEvent}. */
public enum OutboxStatus {
  /** Waiting to be relayed by {@link OutboxRelayJob}. */
  PENDING,
  /** Successfully handled by its consumer. */
  PROCESSED,
  /** Exhausted maximum retry attempts; requires operator inspection. */
  DEAD_LETTER
}

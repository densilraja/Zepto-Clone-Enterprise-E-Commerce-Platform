package com.zepto.common.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Persisted domain event written inside the same database transaction as the business entity so
 * downstream side-effects (emails, Razorpay refunds) are never lost on a JVM crash.
 */
@Getter
@Entity
@Table(name = "outbox_events")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxEvent {

  private static final int MAX_ERROR_LENGTH = 500;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "aggregate_type", nullable = false, length = 64)
  private String aggregateType;

  @Column(name = "aggregate_id", nullable = false, length = 64)
  private String aggregateId;

  @Column(name = "event_type", nullable = false, length = 64)
  private String eventType;

  @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
  private String payload;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private OutboxStatus status;

  @Column(name = "attempts", nullable = false)
  private int attempts;

  @Column(name = "last_error", length = 500)
  private String lastError;

  @Column(name = "next_attempt_at", nullable = false)
  private Instant nextAttemptAt;

  @Column(name = "processed_at")
  private Instant processedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  /**
   * Creates a new pending outbox event ready for immediate relay.
   *
   * @param aggregateType entity type (e.g. {@code Order}, {@code Payment})
   * @param aggregateId entity id as string
   * @param eventType logical handler key
   * @param payload JSON-serialized payload
   * @param now current UTC timestamp
   */
  public OutboxEvent(
      String aggregateType, String aggregateId, String eventType, String payload, Instant now) {
    this.aggregateType = aggregateType;
    this.aggregateId = aggregateId;
    this.eventType = eventType;
    this.payload = payload;
    this.status = OutboxStatus.PENDING;
    this.attempts = 0;
    this.nextAttemptAt = now;
    this.createdAt = now;
    this.updatedAt = now;
  }

  /**
   * Marks the event as successfully processed.
   *
   * @param now completion timestamp
   */
  public void markProcessed(Instant now) {
    this.status = OutboxStatus.PROCESSED;
    this.processedAt = now;
    this.lastError = null;
    this.updatedAt = now;
  }

  /**
   * Records a failed delivery attempt and schedules exponential backoff or dead-letters the event.
   *
   * @param error failure message
   * @param now current UTC timestamp
   * @param maxAttempts maximum attempts before moving to {@link OutboxStatus#DEAD_LETTER}
   */
  public void recordFailure(String error, Instant now, int maxAttempts) {
    this.attempts += 1;
    this.lastError =
        error != null && error.length() > MAX_ERROR_LENGTH
            ? error.substring(0, MAX_ERROR_LENGTH)
            : error;
    this.updatedAt = now;
    if (this.attempts >= maxAttempts) {
      this.status = OutboxStatus.DEAD_LETTER;
    } else {
      long backoffSeconds = (long) Math.min(3600, Math.pow(2, this.attempts) * 5);
      this.nextAttemptAt = now.plusSeconds(backoffSeconds);
    }
  }
}

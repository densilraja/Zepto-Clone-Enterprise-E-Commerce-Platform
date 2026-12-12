package com.zepto.payment.entity;

import com.zepto.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A raw gateway webhook delivery (table {@code payment_webhook_events}), kept for audit and to
 * ignore duplicates: Razorpay may deliver the same event more than once.
 */
@Getter
@Entity
@Table(name = "payment_webhook_events")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentWebhookEvent extends BaseEntity {

  /** Value of {@code X-Razorpay-Event-Id}. */
  @Column(name = "event_id", nullable = false, unique = true, length = 64)
  private String eventId;

  @Column(name = "event_type", nullable = false, length = 64)
  private String eventType;

  /** Verbatim JSON body. */
  @Lob
  @Column(name = "payload", nullable = false, columnDefinition = "LONGTEXT")
  private String payload;

  @Column(name = "received_at", nullable = false)
  private Instant receivedAt;

  /**
   * Creates an event record.
   *
   * @param eventId gateway event id
   * @param eventType event type, for example {@code payment.captured}
   * @param payload raw JSON
   * @param receivedAt receipt time
   */
  public PaymentWebhookEvent(String eventId, String eventType, String payload, Instant receivedAt) {
    this.eventId = eventId;
    this.eventType = eventType;
    this.payload = payload;
    this.receivedAt = receivedAt;
  }
}

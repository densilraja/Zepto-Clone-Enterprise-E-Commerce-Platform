package com.zepto.delivery.entity;

import com.zepto.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One tracking event of a delivery (table {@code delivery_tracking}). */
@Getter
@Entity
@Table(name = "delivery_tracking")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryTracking extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "delivery_id", nullable = false)
  private Delivery delivery;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private DeliveryStatus status;

  @Column(name = "note", length = 255)
  private String note;

  @Column(name = "recorded_at", nullable = false)
  private Instant recordedAt;

  /**
   * Creates an event.
   *
   * @param delivery the delivery
   * @param status status reached
   * @param note optional note
   * @param recordedAt event time
   */
  DeliveryTracking(Delivery delivery, DeliveryStatus status, String note, Instant recordedAt) {
    this.delivery = delivery;
    this.status = status;
    this.note = note;
    this.recordedAt = recordedAt;
  }
}

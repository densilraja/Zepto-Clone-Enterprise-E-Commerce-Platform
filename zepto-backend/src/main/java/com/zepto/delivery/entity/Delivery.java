package com.zepto.delivery.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.common.exception.InvalidStateTransitionException;
import com.zepto.order.entity.Order;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * The delivery of one order by one partner (table {@code deliveries}). Every status change is also
 * recorded as a {@link DeliveryTracking} event for the customer's tracking view.
 */
@Getter
@Entity
@Table(name = "deliveries")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Delivery extends BaseEntity {

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "order_id", nullable = false, unique = true)
  private Order order;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "partner_id", nullable = false)
  private DeliveryPartner partner;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private DeliveryStatus status;

  @Column(name = "assigned_at", nullable = false)
  private Instant assignedAt;

  @Column(name = "picked_up_at")
  private Instant pickedUpAt;

  @Column(name = "delivered_at")
  private Instant deliveredAt;

  @OrderBy("recordedAt ASC, id ASC")
  @OneToMany(mappedBy = "delivery", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<DeliveryTracking> events = new ArrayList<>();

  /**
   * Creates an assigned delivery and its first tracking event.
   *
   * @param order the order
   * @param partner the partner
   * @param now assignment time
   */
  @SuppressWarnings("this-escape")
  public Delivery(Order order, DeliveryPartner partner, Instant now) {
    this.order = order;
    this.partner = partner;
    this.status = DeliveryStatus.ASSIGNED;
    this.assignedAt = now;
    events.add(
        new DeliveryTracking(this, DeliveryStatus.ASSIGNED, "Delivery partner assigned", now));
  }

  /**
   * Moves the delivery to a new status and records a tracking event.
   *
   * @param next target status
   * @param note optional note shown to the customer
   * @param now current time
   * @throws InvalidStateTransitionException if the transition is not allowed
   */
  public void advance(DeliveryStatus next, String note, Instant now) {
    if (!status.nextStatuses().contains(next)) {
      throw new InvalidStateTransitionException(
          "Delivery cannot move from " + status + " to " + next);
    }
    status = next;
    if (next == DeliveryStatus.PICKED_UP) {
      pickedUpAt = now;
    } else if (next == DeliveryStatus.DELIVERED) {
      deliveredAt = now;
    }
    events.add(new DeliveryTracking(this, next, note, now));
  }

  /**
   * Returns the tracking events in time order.
   *
   * @return an unmodifiable view of the events
   */
  public List<DeliveryTracking> getEvents() {
    return Collections.unmodifiableList(events);
  }
}

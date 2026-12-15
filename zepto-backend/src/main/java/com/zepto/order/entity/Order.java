package com.zepto.order.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.common.exception.InvalidStateTransitionException;
import com.zepto.user.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A customer order (table {@code orders}).
 *
 * <p>The delivery address, contact details and line prices are snapshots taken at placement, so
 * later changes to addresses or products do not alter the order. {@code status} only changes
 * through {@link #transitionTo}, which enforces {@link OrderStatus#canTransitionTo}; concurrent
 * changes are detected by the optimistic-lock {@code version}.
 */
@Getter
@Entity
@Table(name = "orders")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order extends BaseEntity {

  /** Public, non-guessable order number, for example {@code ZPT-20261212-01J...}. */
  @Column(name = "order_number", nullable = false, unique = true, length = 40)
  private String orderNumber;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private User user;

  @OrderBy("id ASC")
  @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<OrderItem> items = new ArrayList<>();

  @Enumerated(EnumType.STRING)
  @Column(name = "order_status", nullable = false, length = 30)
  private OrderStatus status;

  @Column(name = "subtotal", nullable = false, precision = 10, scale = 2)
  private BigDecimal subtotal;

  @Column(name = "discount_amount", nullable = false, precision = 10, scale = 2)
  private BigDecimal discountAmount;

  /** Amount payable: subtotal minus discount. */
  @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
  private BigDecimal totalAmount;

  @Setter
  @Column(name = "coupon_code", length = 30)
  private String couponCode;

  @Column(name = "recipient_name", nullable = false, length = 100)
  private String recipientName;

  @Column(name = "delivery_address", nullable = false, length = 500)
  private String deliveryAddress;

  @Column(name = "contact_number", nullable = false, length = 15)
  private String contactNumber;

  @Column(name = "delivery_latitude", precision = 10, scale = 7)
  private BigDecimal deliveryLatitude;

  @Column(name = "delivery_longitude", precision = 10, scale = 7)
  private BigDecimal deliveryLongitude;

  /** Unpaid orders are expired after this instant. */
  @Column(name = "payment_due_at")
  private Instant paymentDueAt;

  @Column(name = "cancelled_at")
  private Instant cancelledAt;

  @Column(name = "cancellation_reason", length = 255)
  private String cancellationReason;

  @Column(name = "delivered_at")
  private Instant deliveredAt;

  /**
   * Creates an order in {@link OrderStatus#PENDING_PAYMENT} with zero totals; lines are added with
   * {@link #addItem} and totals set with {@link #applyTotals}.
   *
   * @param orderNumber unique order number
   * @param user customer
   * @param recipientName recipient name
   * @param deliveryAddress formatted address
   * @param contactNumber recipient phone
   * @param deliveryLatitude optional GPS latitude snapshot
   * @param deliveryLongitude optional GPS longitude snapshot
   * @param paymentDueAt payment deadline
   */
  @Builder
  @SuppressWarnings("checkstyle:ParameterNumber")
  public Order(
      String orderNumber,
      User user,
      String recipientName,
      String deliveryAddress,
      String contactNumber,
      BigDecimal deliveryLatitude,
      BigDecimal deliveryLongitude,
      Instant paymentDueAt) {
    this.orderNumber = orderNumber;
    this.user = user;
    this.recipientName = recipientName;
    this.deliveryAddress = deliveryAddress;
    this.contactNumber = contactNumber;
    this.deliveryLatitude = deliveryLatitude;
    this.deliveryLongitude = deliveryLongitude;
    this.paymentDueAt = paymentDueAt;
    this.status = OrderStatus.PENDING_PAYMENT;
    this.subtotal = BigDecimal.ZERO;
    this.discountAmount = BigDecimal.ZERO;
    this.totalAmount = BigDecimal.ZERO;
  }

  /**
   * Adds a line.
   *
   * @param item the line; its order is set to this order
   */
  public void addItem(OrderItem item) {
    item.attachTo(this);
    items.add(item);
  }

  /**
   * Returns the lines.
   *
   * @return an unmodifiable view of the lines
   */
  public List<OrderItem> getItems() {
    return Collections.unmodifiableList(items);
  }

  /**
   * Sets subtotal, discount and total.
   *
   * @param newSubtotal sum of line totals
   * @param discount coupon discount
   */
  public void applyTotals(BigDecimal newSubtotal, BigDecimal discount) {
    this.subtotal = newSubtotal;
    this.discountAmount = discount;
    this.totalAmount = newSubtotal.subtract(discount);
  }

  /**
   * Moves the order to a new status.
   *
   * @param next target status
   * @param now current time, recorded for cancellation and delivery
   * @throws InvalidStateTransitionException if the transition is not allowed
   */
  public void transitionTo(OrderStatus next, Instant now) {
    if (!status.canTransitionTo(next)) {
      throw new InvalidStateTransitionException(
          "Order " + orderNumber + " cannot move from " + status + " to " + next);
    }
    status = next;
    if (next == OrderStatus.CANCELLED) {
      cancelledAt = now;
    } else if (next == OrderStatus.DELIVERED) {
      deliveredAt = now;
    }
  }

  /**
   * Cancels the order with a reason.
   *
   * @param reason why the order is cancelled
   * @param now current time
   */
  public void cancel(String reason, Instant now) {
    transitionTo(OrderStatus.CANCELLED, now);
    cancellationReason = reason;
  }
}

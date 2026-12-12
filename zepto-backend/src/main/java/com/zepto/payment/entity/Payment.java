package com.zepto.payment.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.order.entity.Order;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The payment of an order (table {@code payments}); one per order.
 *
 * <p>{@code amount} is always the order's server-side total, never a client value. The gateway
 * signature is stored for audit but never returned by the API.
 */
@Getter
@Setter
@Entity
@Table(name = "payments")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends BaseEntity {

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "order_id", nullable = false, unique = true)
  private Order order;

  /** Razorpay order id ({@code order_...}). */
  @Column(name = "razorpay_order_id", nullable = false, unique = true, length = 64)
  private String razorpayOrderId;

  /** Razorpay payment id ({@code pay_...}), set once paid. */
  @Column(name = "razorpay_payment_id", unique = true, length = 64)
  private String razorpayPaymentId;

  /** Signature returned by Checkout; audit only. */
  @Column(name = "razorpay_signature", length = 128)
  private String razorpaySignature;

  @Column(name = "amount", nullable = false, precision = 10, scale = 2)
  private BigDecimal amount;

  @Column(name = "currency", nullable = false, length = 3)
  private String currency;

  @Enumerated(EnumType.STRING)
  @Column(name = "payment_status", nullable = false, length = 20)
  private PaymentStatus status;

  /** Method reported by the gateway, for example {@code upi} or {@code card}. */
  @Column(name = "payment_method", length = 30)
  private String method;

  @Column(name = "failure_reason", length = 255)
  private String failureReason;

  /** Razorpay refund id ({@code rfnd_...}). */
  @Column(name = "refund_id", length = 64)
  private String refundId;

  @Column(name = "paid_at")
  private Instant paidAt;

  /**
   * Creates a payment in {@link PaymentStatus#CREATED}.
   *
   * @param order the order being paid
   * @param razorpayOrderId gateway order id
   * @param amount amount in rupees
   * @param currency ISO currency code
   */
  public Payment(Order order, String razorpayOrderId, BigDecimal amount, String currency) {
    this.order = order;
    this.razorpayOrderId = razorpayOrderId;
    this.amount = amount;
    this.currency = currency;
    this.status = PaymentStatus.CREATED;
  }

  /**
   * Records a successful payment.
   *
   * @param paymentId gateway payment id
   * @param signature checkout signature, may be {@code null} for webhooks
   * @param paymentMethod method reported by the gateway, may be {@code null}
   * @param now current time
   */
  public void markSucceeded(String paymentId, String signature, String paymentMethod, Instant now) {
    this.status = PaymentStatus.SUCCESS;
    this.razorpayPaymentId = paymentId;
    if (signature != null) {
      this.razorpaySignature = signature;
    }
    if (paymentMethod != null) {
      this.method = paymentMethod;
    }
    this.failureReason = null;
    this.paidAt = now;
  }

  /**
   * Records a failed payment.
   *
   * @param reason failure reason
   */
  public void markFailed(String reason) {
    this.status = PaymentStatus.FAILED;
    this.failureReason = reason;
  }
}

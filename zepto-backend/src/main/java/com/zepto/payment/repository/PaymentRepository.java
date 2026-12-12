package com.zepto.payment.repository;

import com.zepto.payment.entity.Payment;
import com.zepto.payment.entity.PaymentStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link Payment}. */
public interface PaymentRepository extends JpaRepository<Payment, Long> {

  /**
   * Finds the payment of an order.
   *
   * @param orderId order id
   * @return the payment, if one was created
   */
  @EntityGraph(attributePaths = {"order", "order.user"})
  Optional<Payment> findByOrderId(Long orderId);

  /**
   * Finds a payment by gateway order id.
   *
   * @param razorpayOrderId gateway order id
   * @return the payment, if any
   */
  @EntityGraph(attributePaths = {"order", "order.user"})
  Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);

  /**
   * Finds a payment by gateway payment id.
   *
   * @param razorpayPaymentId gateway payment id
   * @return the payment, if any
   */
  @EntityGraph(attributePaths = "order")
  Optional<Payment> findByRazorpayPaymentId(String razorpayPaymentId);

  /**
   * Lists payments, optionally by status.
   *
   * @param status status filter, or {@code null}
   * @param pageable page request
   * @return one page of payments
   */
  @EntityGraph(attributePaths = "order")
  @Query("select p from Payment p where (:status is null or p.status = :status)")
  Page<Payment> search(@Param("status") PaymentStatus status, Pageable pageable);
}

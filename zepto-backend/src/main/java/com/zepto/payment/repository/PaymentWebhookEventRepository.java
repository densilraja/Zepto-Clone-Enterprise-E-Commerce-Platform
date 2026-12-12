package com.zepto.payment.repository;

import com.zepto.payment.entity.PaymentWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for {@link PaymentWebhookEvent}. */
public interface PaymentWebhookEventRepository extends JpaRepository<PaymentWebhookEvent, Long> {

  /**
   * Tells whether an event was already received.
   *
   * @param eventId gateway event id
   * @return {@code true} for a duplicate delivery
   */
  boolean existsByEventId(String eventId);
}

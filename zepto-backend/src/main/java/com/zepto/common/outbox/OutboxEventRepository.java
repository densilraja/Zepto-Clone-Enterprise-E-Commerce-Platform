package com.zepto.common.outbox;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link OutboxEvent} rows polled by {@link OutboxRelayJob}. */
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

  /**
   * Fetches up to 50 due outbox events in FIFO order.
   *
   * @param status target status (typically {@link OutboxStatus#PENDING})
   * @param now current UTC cutoff
   * @return due outbox events
   */
  List<OutboxEvent> findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(
      OutboxStatus status, Instant now);

  /**
   * Counts events in a given status (used for monitoring and tests).
   *
   * @param status status to count
   * @return number of matching rows
   */
  long countByStatus(OutboxStatus status);
}

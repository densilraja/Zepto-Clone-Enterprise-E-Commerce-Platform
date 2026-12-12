package com.zepto.common.idempotency;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for {@link IdempotencyRecord}. */
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

  /**
   * Finds the record for a user, operation and key.
   *
   * @param userId owner of the key
   * @param operation logical operation
   * @param idempotencyKey client key
   * @return the record, if the key was used before
   */
  Optional<IdempotencyRecord> findByUserIdAndOperationAndIdempotencyKey(
      Long userId, String operation, String idempotencyKey);
}

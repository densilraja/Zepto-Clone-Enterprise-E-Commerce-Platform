package com.zepto.common.idempotency;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Looks up and records idempotency keys.
 *
 * <p>Keys are optional: when the client sends none, every request is processed. A concurrent
 * duplicate that races past the lookup is stopped by the unique constraint and answered with 409.
 */
@Service
@RequiredArgsConstructor
public class IdempotencyService {

  /** Maximum accepted key length; longer keys are rejected by validation in the controller. */
  public static final int MAX_KEY_LENGTH = 100;

  /** HTTP header carrying the key. */
  public static final String HEADER = "Idempotency-Key";

  private final IdempotencyRecordRepository repository;

  /**
   * Returns the resource created earlier with the same key, if any.
   *
   * @param userId owner of the key
   * @param operation logical operation
   * @param key client key, may be {@code null} or blank
   * @return id of the previously created resource
   */
  @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
  public Optional<Long> findExisting(Long userId, String operation, String key) {
    if (key == null || key.isBlank()) {
      return Optional.empty();
    }
    return repository
        .findByUserIdAndOperationAndIdempotencyKey(userId, operation, key)
        .map(IdempotencyRecord::getResourceId);
  }

  /**
   * Records that a key produced a resource. Joins the caller's transaction so that the record is
   * rolled back together with the resource if the operation fails.
   *
   * @param userId owner of the key
   * @param operation logical operation
   * @param key client key, ignored when {@code null} or blank
   * @param resourceId id of the created resource
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void record(Long userId, String operation, String key, Long resourceId) {
    if (key == null || key.isBlank()) {
      return;
    }
    repository.save(new IdempotencyRecord(key, userId, operation, resourceId));
  }
}

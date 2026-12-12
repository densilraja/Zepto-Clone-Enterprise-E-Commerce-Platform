package com.zepto.common.idempotency;

import com.zepto.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Remembers which resource a client created with a given {@code Idempotency-Key}, so that a retried
 * request returns the original result instead of creating a duplicate.
 *
 * <p>Table {@code idempotency_records}; the triple (user, operation, key) is unique.
 */
@Getter
@Entity
@Table(
    name = "idempotency_records",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_idempotency_user_operation_key",
            columnNames = {"user_id", "operation", "idempotency_key"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdempotencyRecord extends BaseEntity {

  /** Value of the client's {@code Idempotency-Key} header. */
  @Column(name = "idempotency_key", nullable = false, length = 100)
  private String idempotencyKey;

  /** Id of the user who sent the request; keys are scoped per user. */
  @Column(name = "user_id", nullable = false)
  private Long userId;

  /** Logical operation, for example {@code PLACE_ORDER}. */
  @Column(name = "operation", nullable = false, length = 50)
  private String operation;

  /** Id of the resource created by the first request. */
  @Column(name = "resource_id", nullable = false)
  private Long resourceId;

  /**
   * Creates a record.
   *
   * @param idempotencyKey client key
   * @param userId owner of the key
   * @param operation logical operation
   * @param resourceId id of the created resource
   */
  public IdempotencyRecord(String idempotencyKey, Long userId, String operation, Long resourceId) {
    this.idempotencyKey = idempotencyKey;
    this.userId = userId;
    this.operation = operation;
    this.resourceId = resourceId;
  }
}

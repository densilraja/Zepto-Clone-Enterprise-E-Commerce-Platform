package com.zepto.support;

import com.zepto.common.entity.BaseEntity;
import org.springframework.test.util.ReflectionTestUtils;

/** Helpers for entities in unit tests, where no database assigns ids. */
public final class Entities {

  private Entities() {}

  /**
   * Sets the id of an entity.
   *
   * @param entity the entity
   * @param id the id
   * @param <T> entity type
   * @return the same entity
   */
  public static <T extends BaseEntity> T withId(T entity, long id) {
    ReflectionTestUtils.setField(entity, BaseEntity.class, "id", id, Long.class);
    return entity;
  }
}

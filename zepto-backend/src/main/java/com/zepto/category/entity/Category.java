package com.zepto.category.entity;

import com.zepto.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A product category (table {@code categories}).
 *
 * <p>Names are unique. Inactive categories are hidden from shoppers but kept for administrators;
 * soft-deleted categories ({@code deletedAt} set) are hidden everywhere.
 */
@Getter
@Setter
@Entity
@Table(name = "categories")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category extends BaseEntity {

  @Column(name = "name", nullable = false, unique = true, length = 100)
  private String name;

  @Column(name = "description", length = 500)
  private String description;

  @Column(name = "image_url", nullable = false, length = 500)
  private String imageUrl;

  @Column(name = "active", nullable = false)
  private boolean active;

  /** Soft-delete marker. */
  @Column(name = "deleted_at")
  private Instant deletedAt;

  /**
   * Creates an active category.
   *
   * @param name unique name
   * @param description optional description
   * @param imageUrl image shown on the home page
   */
  @Builder
  public Category(String name, String description, String imageUrl) {
    this.name = name;
    this.description = description;
    this.imageUrl = imageUrl;
    this.active = true;
  }

  /**
   * Tells whether shoppers can see the category.
   *
   * @return {@code true} if active and not deleted
   */
  public boolean isVisible() {
    return active && deletedAt == null;
  }
}

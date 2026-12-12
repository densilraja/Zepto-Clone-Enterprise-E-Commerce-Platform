package com.zepto.productimage.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.product.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * An image of a product (table {@code product_images}).
 *
 * <p>{@code storageKey} is a server-generated name inside the storage backend; the client file name
 * is never used. The image with the lowest {@code sortOrder} is the primary image.
 */
@Getter
@Entity
@Table(name = "product_images")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductImage extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private Product product;

  /** Key of the object in the storage backend. */
  @Column(name = "storage_key", nullable = false, unique = true, length = 200)
  private String storageKey;

  /** Public URL of the image. */
  @Column(name = "url", nullable = false, length = 500)
  private String url;

  /** Detected MIME type, for example {@code image/png}. */
  @Column(name = "content_type", nullable = false, length = 50)
  private String contentType;

  @Column(name = "size_bytes", nullable = false)
  private long sizeBytes;

  @Column(name = "sort_order", nullable = false)
  private int sortOrder;

  /**
   * Creates an image record.
   *
   * @param product owning product
   * @param storageKey key in the storage backend
   * @param url public URL
   * @param contentType detected MIME type
   * @param sizeBytes size in bytes
   * @param sortOrder display position
   */
  @Builder
  public ProductImage(
      Product product,
      String storageKey,
      String url,
      String contentType,
      long sizeBytes,
      int sortOrder) {
    this.product = product;
    this.storageKey = storageKey;
    this.url = url;
    this.contentType = contentType;
    this.sizeBytes = sizeBytes;
    this.sortOrder = sortOrder;
  }
}

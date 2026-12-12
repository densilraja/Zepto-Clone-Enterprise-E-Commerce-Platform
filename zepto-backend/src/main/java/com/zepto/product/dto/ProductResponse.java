package com.zepto.product.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * A product with its stock availability.
 *
 * @param id product id
 * @param name name
 * @param description description
 * @param price list price
 * @param discountPrice sale price, may be {@code null}
 * @param effectivePrice price the shopper pays
 * @param brand brand
 * @param unit pack size
 * @param active whether shoppers can see it
 * @param categoryId category id
 * @param categoryName category name
 * @param vendorId owning vendor, or {@code null} for platform products
 * @param vendorName shop name of the vendor
 * @param images images in display order
 * @param availableQuantity units available to buy now
 * @param inStock whether {@code availableQuantity} is above zero
 * @param createdAt creation time
 * @param updatedAt last update time
 */
public record ProductResponse(
    Long id,
    String name,
    String description,
    BigDecimal price,
    BigDecimal discountPrice,
    BigDecimal effectivePrice,
    String brand,
    String unit,
    boolean active,
    Long categoryId,
    String categoryName,
    Long vendorId,
    String vendorName,
    List<ProductImageResponse> images,
    int availableQuantity,
    boolean inStock,
    Instant createdAt,
    Instant updatedAt) {

  /**
   * Makes the image list immutable.
   *
   * @param id product id
   * @param name name
   * @param description description
   * @param price list price
   * @param discountPrice sale price, may be {@code null}
   * @param effectivePrice price the shopper pays
   * @param brand brand
   * @param unit pack size
   * @param active whether shoppers can see it
   * @param categoryId category id
   * @param categoryName category name
   * @param vendorId owning vendor, or {@code null} for platform products
   * @param vendorName shop name of the vendor
   * @param images images in display order
   * @param availableQuantity units available to buy now
   * @param inStock whether {@code availableQuantity} is above zero
   * @param createdAt creation time
   * @param updatedAt last update time
   */
  public ProductResponse {
    images = images == null ? List.of() : List.copyOf(images);
  }
}

package com.zepto.product.dto;

import java.math.BigDecimal;

/**
 * Filters for product search. Every field is optional.
 *
 * @param q case-insensitive match on name or brand
 * @param categoryId category id
 * @param minPrice minimum list price
 * @param maxPrice maximum list price
 * @param inStock when {@code true}, only products with available stock
 * @param vendorId vendor id; set by the server for vendor views
 */
public record ProductSearchCriteria(
    String q,
    Long categoryId,
    BigDecimal minPrice,
    BigDecimal maxPrice,
    Boolean inStock,
    Long vendorId) {

  /**
   * Returns a copy restricted to one vendor.
   *
   * @param vendorId vendor id
   * @return the restricted criteria
   */
  public ProductSearchCriteria forVendor(Long vendorId) {
    return new ProductSearchCriteria(q, categoryId, minPrice, maxPrice, inStock, vendorId);
  }
}

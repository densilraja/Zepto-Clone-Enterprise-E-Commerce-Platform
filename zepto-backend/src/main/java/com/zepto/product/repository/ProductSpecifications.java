package com.zepto.product.repository;

import com.zepto.inventory.entity.Inventory;
import com.zepto.product.dto.ProductSearchCriteria;
import com.zepto.product.entity.Product;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Builds JPA criteria for product search and filtering. */
public final class ProductSpecifications {

  /** Prevents instantiation. */
  private ProductSpecifications() {}

  /**
   * Builds the specification for a search.
   *
   * @param criteria filters; {@code null} fields are ignored
   * @param shopperView when {@code true}, only active products of visible categories match
   * @return the specification
   */
  public static Specification<Product> matching(
      ProductSearchCriteria criteria, boolean shopperView) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      predicates.add(cb.isNull(root.get("deletedAt")));
      if (shopperView) {
        predicates.add(cb.isTrue(root.get("active")));
        predicates.add(cb.isTrue(root.get("category").get("active")));
        predicates.add(cb.isNull(root.get("category").get("deletedAt")));
      }
      if (criteria.q() != null && !criteria.q().isBlank()) {
        String like = "%" + criteria.q().trim().toLowerCase(Locale.ROOT) + "%";
        predicates.add(
            cb.or(
                cb.like(cb.lower(root.get("name")), like),
                cb.like(cb.lower(root.get("brand")), like)));
      }
      if (criteria.categoryId() != null) {
        predicates.add(cb.equal(root.get("category").get("id"), criteria.categoryId()));
      }
      if (criteria.vendorId() != null) {
        predicates.add(cb.equal(root.get("vendor").get("id"), criteria.vendorId()));
      }
      if (criteria.minPrice() != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("price"), criteria.minPrice()));
      }
      if (criteria.maxPrice() != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("price"), criteria.maxPrice()));
      }
      if (Boolean.TRUE.equals(criteria.inStock())) {
        Subquery<Long> stock = query.subquery(Long.class);
        Root<Inventory> inventory = stock.from(Inventory.class);
        stock
            .select(inventory.get("id"))
            .where(
                cb.equal(inventory.get("product"), root),
                cb.greaterThan(
                    cb.diff(
                        inventory.<Integer>get("totalQuantity"),
                        inventory.<Integer>get("reservedQuantity")),
                    0));
        predicates.add(cb.exists(stock));
      }
      return cb.and(predicates.toArray(Predicate[]::new));
    };
  }
}

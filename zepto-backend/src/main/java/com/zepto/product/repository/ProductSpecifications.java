package com.zepto.product.repository;

import com.zepto.inventory.entity.Inventory;
import com.zepto.product.dto.ProductSearchCriteria;
import com.zepto.product.entity.Product;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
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
        addShopperVisibility(predicates, root, cb);
      }
      addTextSearch(predicates, criteria.q(), root, cb);
      addFilters(predicates, criteria, root, cb);
      if (Boolean.TRUE.equals(criteria.inStock())) {
        predicates.add(cb.exists(inStock(root, query, cb)));
      }
      return cb.and(predicates.toArray(Predicate[]::new));
    };
  }

  /**
   * Restricts results to active products in visible categories.
   *
   * @param predicates predicate list to add to
   * @param root product root
   * @param cb criteria builder
   */
  private static void addShopperVisibility(
      List<Predicate> predicates, Root<Product> root, CriteriaBuilder cb) {
    predicates.add(cb.isTrue(root.get("active")));
    predicates.add(cb.isTrue(root.get("category").get("active")));
    predicates.add(cb.isNull(root.get("category").get("deletedAt")));
  }

  /**
   * Adds multi-token case-insensitive matching across product name, brand, and description so
   * queries like {@code "organic apple"} match all tokens regardless of word order.
   *
   * @param predicates predicate list to add to
   * @param q free-text query, may be {@code null} or blank
   * @param root product root
   * @param cb criteria builder
   */
  private static void addTextSearch(
      List<Predicate> predicates, String q, Root<Product> root, CriteriaBuilder cb) {
    if (q == null || q.isBlank()) {
      return;
    }
    String[] tokens = q.trim().toLowerCase(Locale.ROOT).split("\\s+");
    for (String token : tokens) {
      if (token.isEmpty()) {
        continue;
      }
      String like = "%" + token + "%";
      predicates.add(
          cb.or(
              cb.like(cb.lower(root.get("name")), like),
              cb.like(cb.lower(root.get("brand")), like),
              cb.like(cb.lower(root.get("description")), like)));
    }
  }

  /**
   * Adds the category, vendor and price filters that are set.
   *
   * @param predicates predicate list to add to
   * @param criteria filters
   * @param root product root
   * @param cb criteria builder
   */
  private static void addFilters(
      List<Predicate> predicates,
      ProductSearchCriteria criteria,
      Root<Product> root,
      CriteriaBuilder cb) {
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
  }

  /**
   * Builds a subquery that finds an inventory row with available stock for the product.
   *
   * @param root product root
   * @param query enclosing query
   * @param cb criteria builder
   * @return the subquery
   */
  private static Subquery<Long> inStock(
      Root<Product> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
    Subquery<Long> stock = query.subquery(Long.class);
    Root<Inventory> inventory = stock.from(Inventory.class);
    return stock
        .select(inventory.get("id"))
        .where(
            cb.equal(inventory.get("product"), root),
            cb.greaterThan(
                cb.diff(
                    inventory.<Integer>get("totalQuantity"),
                    inventory.<Integer>get("reservedQuantity")),
                0));
  }
}

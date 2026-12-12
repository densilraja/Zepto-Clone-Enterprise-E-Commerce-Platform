package com.zepto.product.repository;

import com.zepto.product.entity.Product;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence and search for {@link Product}. */
public interface ProductRepository
    extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

  /**
   * Searches products, fetching category and vendor in the same query to avoid N+1 selects.
   *
   * @param spec search criteria
   * @param pageable page request
   * @return one page of products
   */
  @Override
  @EntityGraph(attributePaths = {"category", "vendor"})
  Page<Product> findAll(Specification<Product> spec, Pageable pageable);

  /**
   * Finds a non-deleted product with its category and vendor.
   *
   * @param id product id
   * @return the product, if it exists and is not deleted
   */
  @EntityGraph(attributePaths = {"category", "vendor"})
  Optional<Product> findByIdAndDeletedAtIsNull(Long id);

  /**
   * Tells whether a vendor (or the platform when {@code vendorId} is {@code null}) already lists a
   * product with this name.
   *
   * @param name product name
   * @param vendorId vendor id or {@code null}
   * @return {@code true} if taken
   */
  @Query(
      """
      select count(p) > 0 from Product p
      where lower(p.name) = lower(:name) and p.deletedAt is null
        and ((:vendorId is null and p.vendor is null) or p.vendor.id = :vendorId)
      """)
  boolean existsActiveName(@Param("name") String name, @Param("vendorId") Long vendorId);

  /**
   * Tells whether a category still has non-deleted products.
   *
   * @param categoryId category id
   * @return {@code true} if it has products
   */
  boolean existsByCategoryIdAndDeletedAtIsNull(Long categoryId);

  /**
   * Deactivates every product of a vendor, for example when the vendor is suspended.
   *
   * @param vendorId vendor id
   * @return number of products changed
   */
  @Modifying
  @Query("update Product p set p.active = false where p.vendor.id = :vendorId and p.active = true")
  int deactivateByVendor(@Param("vendorId") Long vendorId);
}

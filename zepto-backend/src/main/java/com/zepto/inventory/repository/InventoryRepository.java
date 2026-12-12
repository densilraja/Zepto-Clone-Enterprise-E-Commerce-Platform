package com.zepto.inventory.repository;

import com.zepto.inventory.entity.Inventory;
import com.zepto.inventory.entity.InventoryStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link Inventory}. */
public interface InventoryRepository extends JpaRepository<Inventory, Long> {

  /**
   * Finds the inventory of a product.
   *
   * @param productId product id
   * @return the inventory, if any
   */
  Optional<Inventory> findByProductId(Long productId);

  /**
   * Locks the inventory rows of several products for update ({@code SELECT ... FOR UPDATE}),
   * ordered by product id so concurrent orders always lock in the same order and cannot deadlock.
   * Waits at most 5 seconds for a lock.
   *
   * @param productIds product ids
   * @return the locked rows
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
  @EntityGraph(attributePaths = "product")
  @Query("select i from Inventory i where i.product.id in :productIds order by i.product.id")
  List<Inventory> lockByProductIds(@Param("productIds") Collection<Long> productIds);

  /**
   * Returns available quantity per product without loading entities.
   *
   * @param productIds product ids
   * @return one row per product that has inventory
   */
  @Query(
      "select new com.zepto.inventory.repository.InventoryRepository$Availability("
          + "i.product.id, i.totalQuantity - i.reservedQuantity)"
          + " from Inventory i where i.product.id in :productIds")
  List<Availability> findAvailability(@Param("productIds") Collection<Long> productIds);

  /**
   * Lists inventory for management screens, optionally by vendor and status.
   *
   * @param vendorId vendor filter, or {@code null} for all
   * @param status status filter, or {@code null} for all
   * @param pageable page request
   * @return one page of inventory rows with their products
   */
  @EntityGraph(attributePaths = "product")
  @Query(
      """
      select i from Inventory i
      where i.product.deletedAt is null
        and (:vendorId is null or i.product.vendor.id = :vendorId)
        and (:status is null or i.status = :status)
      """)
  Page<Inventory> search(
      @Param("vendorId") Long vendorId, @Param("status") InventoryStatus status, Pageable pageable);

  /**
   * Counts rows in a status for a vendor or the whole platform.
   *
   * @param vendorId vendor filter, or {@code null}
   * @param status status
   * @return number of rows
   */
  @Query(
      "select count(i) from Inventory i where i.status = :status and i.product.deletedAt is null"
          + " and (:vendorId is null or i.product.vendor.id = :vendorId)")
  long countByStatus(@Param("vendorId") Long vendorId, @Param("status") InventoryStatus status);

  /**
   * Available quantity of one product.
   *
   * @param productId product id
   * @param available units available
   */
  record Availability(Long productId, Integer available) {}
}

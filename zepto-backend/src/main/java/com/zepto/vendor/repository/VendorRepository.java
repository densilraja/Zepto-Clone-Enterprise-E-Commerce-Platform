package com.zepto.vendor.repository;

import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link Vendor}. */
public interface VendorRepository extends JpaRepository<Vendor, Long> {

  /**
   * Finds the vendor owned by an account.
   *
   * @param userId owning account id
   * @return the vendor, if any
   */
  Optional<Vendor> findByUserId(Long userId);

  /**
   * Tells whether a GSTIN is registered.
   *
   * @param gstNumber GSTIN
   * @return {@code true} if taken
   */
  boolean existsByGstNumber(String gstNumber);

  /**
   * Tells whether a PAN is registered.
   *
   * @param panNumber PAN
   * @return {@code true} if taken
   */
  boolean existsByPanNumber(String panNumber);

  /**
   * Counts vendors in a status, ignoring deleted ones.
   *
   * @param status the status
   * @return number of vendors
   */
  long countByStatusAndDeletedAtIsNull(VendorStatus status);

  /**
   * Lists vendors that are not deleted, optionally filtered by status, with their owners.
   *
   * @param status optional status filter
   * @param pageable page request
   * @return one page of vendors
   */
  @EntityGraph(attributePaths = "user")
  @Query(
      "select v from Vendor v where v.deletedAt is null"
          + " and (:status is null or v.status = :status)")
  Page<Vendor> search(@Param("status") VendorStatus status, Pageable pageable);
}

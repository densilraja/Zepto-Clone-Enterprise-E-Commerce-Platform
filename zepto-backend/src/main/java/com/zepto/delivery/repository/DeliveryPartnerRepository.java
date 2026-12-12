package com.zepto.delivery.repository;

import com.zepto.delivery.entity.DeliveryPartner;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link DeliveryPartner}. */
public interface DeliveryPartnerRepository extends JpaRepository<DeliveryPartner, Long> {

  /**
   * Finds the partner profile of an account.
   *
   * @param userId account id
   * @return the partner, if any
   */
  Optional<DeliveryPartner> findByUserId(Long userId);

  /**
   * Lists partners, optionally only available ones.
   *
   * @param available availability filter, or {@code null}
   * @param pageable page request
   * @return one page of partners
   */
  @EntityGraph(attributePaths = "user")
  @Query(
      "select p from DeliveryPartner p where (:available is null or p.available = :available)"
          + " and p.user.enabled = true")
  Page<DeliveryPartner> search(@Param("available") Boolean available, Pageable pageable);
}

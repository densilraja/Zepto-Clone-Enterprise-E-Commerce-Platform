package com.zepto.delivery.repository;

import com.zepto.delivery.entity.Delivery;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for {@link Delivery}. */
public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

  /**
   * Finds the delivery of an order with its tracking events.
   *
   * @param orderId order id
   * @return the delivery, if assigned
   */
  @EntityGraph(attributePaths = {"events", "partner", "partner.user", "order"})
  Optional<Delivery> findByOrderId(Long orderId);

  /**
   * Finds a delivery of a given partner.
   *
   * @param id delivery id
   * @param partnerId partner id
   * @return the delivery, if it is the partner's
   */
  @EntityGraph(attributePaths = {"events", "order"})
  Optional<Delivery> findByIdAndPartnerId(Long id, Long partnerId);

  /**
   * Lists a partner's deliveries.
   *
   * @param partnerId partner id
   * @param pageable page request
   * @return one page of deliveries
   */
  @EntityGraph(attributePaths = "order")
  Page<Delivery> findByPartnerId(Long partnerId, Pageable pageable);
}

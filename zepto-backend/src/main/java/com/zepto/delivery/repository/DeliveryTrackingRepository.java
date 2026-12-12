package com.zepto.delivery.repository;

import com.zepto.delivery.entity.DeliveryTracking;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for {@link DeliveryTracking}. */
public interface DeliveryTrackingRepository extends JpaRepository<DeliveryTracking, Long> {

  /**
   * Lists the events of a delivery in time order.
   *
   * @param deliveryId delivery id
   * @return events
   */
  List<DeliveryTracking> findByDeliveryIdOrderByRecordedAtAscIdAsc(Long deliveryId);
}

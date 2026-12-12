package com.zepto.delivery.dto;

import com.zepto.delivery.entity.DeliveryStatus;
import java.time.Instant;
import java.util.List;

/**
 * A delivery with its tracking history.
 *
 * @param id delivery id
 * @param orderId order id
 * @param orderNumber order number
 * @param deliveryAddress delivery address
 * @param partnerName partner's name
 * @param partnerPhone partner's phone
 * @param status status
 * @param assignedAt assignment time
 * @param pickedUpAt pickup time
 * @param deliveredAt delivery time
 * @param events tracking events in time order
 */
public record DeliveryResponse(
    Long id,
    Long orderId,
    String orderNumber,
    String deliveryAddress,
    String partnerName,
    String partnerPhone,
    DeliveryStatus status,
    Instant assignedAt,
    Instant pickedUpAt,
    Instant deliveredAt,
    List<TrackingEventResponse> events) {

  /**
   * Makes the event list immutable.
   *
   * @param id delivery id
   * @param orderId order id
   * @param orderNumber order number
   * @param deliveryAddress delivery address
   * @param partnerName partner's name
   * @param partnerPhone partner's phone
   * @param status status
   * @param assignedAt assignment time
   * @param pickedUpAt pickup time
   * @param deliveredAt delivery time
   * @param events tracking events in time order
   */
  public DeliveryResponse {
    events = events == null ? List.of() : List.copyOf(events);
  }
}

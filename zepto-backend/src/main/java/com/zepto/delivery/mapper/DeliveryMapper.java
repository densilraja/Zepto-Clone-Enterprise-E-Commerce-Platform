package com.zepto.delivery.mapper;

import com.zepto.delivery.dto.DeliveryPartnerResponse;
import com.zepto.delivery.dto.DeliveryResponse;
import com.zepto.delivery.dto.TrackingEventResponse;
import com.zepto.delivery.entity.Delivery;
import com.zepto.delivery.entity.DeliveryPartner;
import com.zepto.delivery.entity.DeliveryTracking;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps delivery entities to API responses. */
@Mapper
public interface DeliveryMapper {

  /**
   * Converts a delivery with its events.
   *
   * @param delivery the delivery
   * @return the response
   */
  @Mapping(target = "orderId", source = "order.id")
  @Mapping(target = "orderNumber", source = "order.orderNumber")
  @Mapping(target = "deliveryAddress", source = "order.deliveryAddress")
  @Mapping(target = "partnerName", source = "partner.user.fullName")
  @Mapping(target = "partnerPhone", source = "partner.user.phone")
  DeliveryResponse toResponse(Delivery delivery);

  /**
   * Converts a tracking event.
   *
   * @param event the event
   * @return the response
   */
  TrackingEventResponse toEvent(DeliveryTracking event);

  /**
   * Converts a partner.
   *
   * @param partner the partner
   * @return the response
   */
  @Mapping(target = "userId", source = "user.id")
  @Mapping(target = "name", source = "user.fullName")
  @Mapping(target = "phone", source = "user.phone")
  DeliveryPartnerResponse toPartnerResponse(DeliveryPartner partner);
}

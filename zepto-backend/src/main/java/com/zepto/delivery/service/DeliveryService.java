package com.zepto.delivery.service;

import com.zepto.common.web.PageResponse;
import com.zepto.delivery.dto.AssignDeliveryRequest;
import com.zepto.delivery.dto.CreateDeliveryPartnerRequest;
import com.zepto.delivery.dto.DeliveryPartnerResponse;
import com.zepto.delivery.dto.DeliveryResponse;
import com.zepto.delivery.dto.UpdateDeliveryStatusRequest;
import org.springframework.data.domain.Pageable;

/** Delivery partners, assignment and tracking. */
public interface DeliveryService {

  /**
   * Onboards a delivery partner with a {@code DELIVERY_PARTNER} account.
   *
   * @param request partner details
   * @return the partner
   * @throws com.zepto.common.exception.ResourceAlreadyExistsException if the email or phone is
   *     taken
   */
  DeliveryPartnerResponse createPartner(CreateDeliveryPartnerRequest request);

  /**
   * Lists enabled partners.
   *
   * @param available optional availability filter
   * @param pageable page request
   * @return one page of partners
   */
  PageResponse<DeliveryPartnerResponse> listPartners(Boolean available, Pageable pageable);

  /**
   * Assigns a packed order to an available partner.
   *
   * @param request order and partner
   * @return the new delivery
   * @throws com.zepto.common.exception.InvalidStateTransitionException if the order is not packed
   * @throws com.zepto.common.exception.ResourceAlreadyExistsException if the order already has a
   *     delivery
   * @throws com.zepto.common.exception.BusinessException if the partner is not available
   */
  DeliveryResponse assign(AssignDeliveryRequest request);

  /**
   * Returns the delivery of an order (admin view).
   *
   * @param orderId order id
   * @return the delivery
   */
  DeliveryResponse getByOrder(Long orderId);

  /**
   * Lists the deliveries of the current partner.
   *
   * @param partnerUserId the partner's account id
   * @param pageable page request
   * @return one page of deliveries
   */
  PageResponse<DeliveryResponse> listMine(Long partnerUserId, Pageable pageable);

  /**
   * Moves one of the current partner's deliveries forward and the order with it.
   *
   * @param partnerUserId the partner's account id
   * @param deliveryId delivery id
   * @param request target status and note
   * @return the updated delivery
   * @throws com.zepto.common.exception.InvalidStateTransitionException if the step is not allowed
   */
  DeliveryResponse updateStatus(
      Long partnerUserId, Long deliveryId, UpdateDeliveryStatusRequest request);

  /**
   * Returns the tracking of one of the customer's orders.
   *
   * @param customerId customer id
   * @param orderId order id
   * @return the delivery with its tracking events
   * @throws com.zepto.common.exception.ResourceNotFoundException if the order is not the customer's
   *     or has no delivery yet
   */
  DeliveryResponse trackMine(Long customerId, Long orderId);

  /**
   * Cancels the open delivery of a cancelled order and frees its partner. Does nothing when the
   * order has no delivery.
   *
   * @param orderId order id
   */
  void cancelForOrder(Long orderId);
}

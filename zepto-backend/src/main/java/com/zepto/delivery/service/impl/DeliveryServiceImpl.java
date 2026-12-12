package com.zepto.delivery.service.impl;

import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InvalidStateTransitionException;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.logging.MaskingUtils;
import com.zepto.common.web.PageResponse;
import com.zepto.delivery.dto.AssignDeliveryRequest;
import com.zepto.delivery.dto.CreateDeliveryPartnerRequest;
import com.zepto.delivery.dto.DeliveryPartnerResponse;
import com.zepto.delivery.dto.DeliveryResponse;
import com.zepto.delivery.dto.UpdateDeliveryStatusRequest;
import com.zepto.delivery.entity.Delivery;
import com.zepto.delivery.entity.DeliveryPartner;
import com.zepto.delivery.entity.DeliveryStatus;
import com.zepto.delivery.mapper.DeliveryMapper;
import com.zepto.delivery.repository.DeliveryPartnerRepository;
import com.zepto.delivery.repository.DeliveryRepository;
import com.zepto.delivery.service.DeliveryService;
import com.zepto.order.entity.Order;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.repository.OrderRepository;
import com.zepto.order.service.OrderService;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link DeliveryService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryServiceImpl implements DeliveryService {

  private final DeliveryPartnerRepository partnerRepository;
  private final DeliveryRepository deliveryRepository;
  private final UserRepository userRepository;
  private final OrderRepository orderRepository;
  private final OrderService orderService;
  private final PasswordEncoder passwordEncoder;
  private final DeliveryMapper deliveryMapper;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional
  public DeliveryPartnerResponse createPartner(CreateDeliveryPartnerRequest request) {
    String email = request.email().trim().toLowerCase(Locale.ROOT);
    if (userRepository.existsByEmail(email) || userRepository.existsByPhone(request.phone())) {
      throw new ResourceAlreadyExistsException("An account with this email or phone exists");
    }
    User user =
        userRepository.save(
            User.builder()
                .firstName(request.firstName().trim())
                .lastName(request.lastName().trim())
                .email(email)
                .phone(request.phone())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(UserRole.DELIVERY_PARTNER)
                .build());
    DeliveryPartner partner =
        partnerRepository.save(new DeliveryPartner(user, request.vehicleNumber()));
    log.info("Delivery partner {} onboarded ({})", partner.getId(), MaskingUtils.maskEmail(email));
    return deliveryMapper.toPartnerResponse(partner);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<DeliveryPartnerResponse> listPartners(Boolean available, Pageable pageable) {
    return PageResponse.from(
        partnerRepository.search(available, pageable), deliveryMapper::toPartnerResponse);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public DeliveryResponse assign(AssignDeliveryRequest request) {
    Order order =
        orderRepository
            .findById(request.orderId())
            .orElseThrow(() -> ResourceNotFoundException.of("Order", request.orderId()));
    if (order.getStatus() != OrderStatus.PACKED) {
      throw new InvalidStateTransitionException(
          "Only packed orders can be assigned; order is " + order.getStatus());
    }
    if (deliveryRepository.findByOrderId(order.getId()).isPresent()) {
      throw new ResourceAlreadyExistsException("Order already has a delivery");
    }
    DeliveryPartner partner =
        partnerRepository
            .findById(request.partnerId())
            .orElseThrow(
                () -> ResourceNotFoundException.of("Delivery partner", request.partnerId()));
    if (!partner.isAvailable() || !partner.getUser().isEnabled()) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION, "Delivery partner is not available");
    }
    partner.setAvailable(false);
    Delivery delivery = deliveryRepository.save(new Delivery(order, partner, clock.instant()));
    log.info("Order {} assigned to partner {}", order.getId(), partner.getId());
    return deliveryMapper.toResponse(delivery);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public DeliveryResponse getByOrder(Long orderId) {
    return deliveryMapper.toResponse(requireByOrder(orderId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<DeliveryResponse> listMine(Long partnerUserId, Pageable pageable) {
    DeliveryPartner partner = requirePartner(partnerUserId);
    return PageResponse.from(
        deliveryRepository.findByPartnerId(partner.getId(), pageable), deliveryMapper::toResponse);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public DeliveryResponse updateStatus(
      Long partnerUserId, Long deliveryId, UpdateDeliveryStatusRequest request) {
    DeliveryPartner partner = requirePartner(partnerUserId);
    Delivery delivery =
        deliveryRepository
            .findByIdAndPartnerId(deliveryId, partner.getId())
            .orElseThrow(() -> ResourceNotFoundException.of("Delivery", deliveryId));
    Instant now = clock.instant();
    DeliveryStatus next = request.status();
    switch (next) {
      case PICKED_UP -> {
        delivery.advance(next, noteOr(request.note(), "Picked up, on the way"), now);
        orderService.advanceForDelivery(delivery.getOrder().getId(), OrderStatus.OUT_FOR_DELIVERY);
      }
      case DELIVERED -> {
        delivery.advance(next, noteOr(request.note(), "Delivered"), now);
        orderService.advanceForDelivery(delivery.getOrder().getId(), OrderStatus.DELIVERED);
        partner.setAvailable(true);
      }
      default ->
          throw new InvalidStateTransitionException(
              "A partner can only mark a delivery PICKED_UP or DELIVERED");
    }
    return deliveryMapper.toResponse(delivery);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public DeliveryResponse trackMine(Long customerId, Long orderId) {
    Delivery delivery = requireByOrder(orderId);
    if (!delivery.getOrder().getUser().getId().equals(customerId)) {
      throw ResourceNotFoundException.of("Delivery", orderId);
    }
    return deliveryMapper.toResponse(delivery);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void cancelForOrder(Long orderId) {
    deliveryRepository
        .findByOrderId(orderId)
        .filter(d -> d.getStatus().nextStatuses().contains(DeliveryStatus.CANCELLED))
        .ifPresent(
            delivery -> {
              delivery.advance(DeliveryStatus.CANCELLED, "Order cancelled", clock.instant());
              delivery.getPartner().setAvailable(true);
              log.info("Delivery {} cancelled with order {}", delivery.getId(), orderId);
            });
  }

  /**
   * Loads the delivery of an order or fails with 404.
   *
   * @param orderId order id
   * @return the delivery
   */
  private Delivery requireByOrder(Long orderId) {
    return deliveryRepository
        .findByOrderId(orderId)
        .orElseThrow(() -> new ResourceNotFoundException("No delivery for order " + orderId));
  }

  /**
   * Loads the partner profile of an account or fails with 404.
   *
   * @param userId account id
   * @return the partner
   */
  private DeliveryPartner requirePartner(Long userId) {
    return partnerRepository
        .findByUserId(userId)
        .orElseThrow(() -> new ResourceNotFoundException("No delivery partner profile"));
  }

  /**
   * Returns the note, or a default when it is blank.
   *
   * @param note the partner's note
   * @param fallback default note
   * @return the note to record
   */
  private static String noteOr(String note, String fallback) {
    return note == null || note.isBlank() ? fallback : note.trim();
  }
}

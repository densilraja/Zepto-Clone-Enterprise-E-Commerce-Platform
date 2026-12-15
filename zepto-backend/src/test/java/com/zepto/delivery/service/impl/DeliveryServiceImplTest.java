package com.zepto.delivery.service.impl;

import static com.zepto.support.Entities.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InvalidStateTransitionException;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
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
import com.zepto.order.entity.Order;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.repository.OrderRepository;
import com.zepto.order.service.OrderService;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Unit tests for {@link DeliveryServiceImpl}. */
@ExtendWith(MockitoExtension.class)
class DeliveryServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

  @Mock private DeliveryPartnerRepository partnerRepository;
  @Mock private DeliveryRepository deliveryRepository;
  @Mock private UserRepository userRepository;
  @Mock private OrderRepository orderRepository;
  @Mock private OrderService orderService;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private DeliveryMapper deliveryMapper;

  private DeliveryServiceImpl service;

  @BeforeEach
  void setUp() {
    service =
        new DeliveryServiceImpl(
            partnerRepository,
            deliveryRepository,
            userRepository,
            orderRepository,
            orderService,
            passwordEncoder,
            deliveryMapper,
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  @DisplayName("createPartner normalizes email, encodes password, and saves available partner")
  void createPartnerSuccess() {
    CreateDeliveryPartnerRequest request =
        new CreateDeliveryPartnerRequest(
            " Ravi ",
            " Kumar ",
            " Ravi.Kumar@Example.COM ",
            "9876543210",
            "Pass@123",
            "KA01AB1234");
    when(userRepository.existsByEmail("ravi.kumar@example.com")).thenReturn(false);
    when(userRepository.existsByPhone("9876543210")).thenReturn(false);
    when(passwordEncoder.encode("Pass@123")).thenReturn("hashed-pass");
    when(userRepository.save(any(User.class)))
        .thenAnswer(inv -> withId(inv.getArgument(0, User.class), 10L));
    when(partnerRepository.save(any(DeliveryPartner.class)))
        .thenAnswer(inv -> withId(inv.getArgument(0, DeliveryPartner.class), 20L));
    DeliveryPartnerResponse expected =
        new DeliveryPartnerResponse(20L, 10L, "Ravi Kumar", "9876543210", "KA01AB1234", true);
    when(deliveryMapper.toPartnerResponse(any(DeliveryPartner.class))).thenReturn(expected);

    DeliveryPartnerResponse result = service.createPartner(request);

    assertThat(result).isEqualTo(expected);
    ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(userCaptor.capture());
    User savedUser = userCaptor.getValue();
    assertThat(savedUser.getFirstName()).isEqualTo("Ravi");
    assertThat(savedUser.getLastName()).isEqualTo("Kumar");
    assertThat(savedUser.getEmail()).isEqualTo("ravi.kumar@example.com");
    assertThat(savedUser.getPassword()).isEqualTo("hashed-pass");
    assertThat(savedUser.getRole()).isEqualTo(UserRole.DELIVERY_PARTNER);

    ArgumentCaptor<DeliveryPartner> partnerCaptor = ArgumentCaptor.forClass(DeliveryPartner.class);
    verify(partnerRepository).save(partnerCaptor.capture());
    assertThat(partnerCaptor.getValue().getVehicleNumber()).isEqualTo("KA01AB1234");
    assertThat(partnerCaptor.getValue().isAvailable()).isTrue();
  }

  @Test
  @DisplayName("createPartner rejects duplicate email")
  void createPartnerDuplicateEmail() {
    CreateDeliveryPartnerRequest request =
        new CreateDeliveryPartnerRequest(
            "Ravi", "Kumar", "ravi@example.com", "9876543210", "Pass@123", "KA01AB1234");
    when(userRepository.existsByEmail("ravi@example.com")).thenReturn(true);

    assertThatThrownBy(() -> service.createPartner(request))
        .isInstanceOf(ResourceAlreadyExistsException.class);
    verify(userRepository, never()).save(any());
    verifyNoInteractions(partnerRepository);
  }

  @Test
  @DisplayName("createPartner rejects duplicate phone")
  void createPartnerDuplicatePhone() {
    CreateDeliveryPartnerRequest request =
        new CreateDeliveryPartnerRequest(
            "Ravi", "Kumar", "ravi@example.com", "9876543210", "Pass@123", "KA01AB1234");
    when(userRepository.existsByEmail("ravi@example.com")).thenReturn(false);
    when(userRepository.existsByPhone("9876543210")).thenReturn(true);

    assertThatThrownBy(() -> service.createPartner(request))
        .isInstanceOf(ResourceAlreadyExistsException.class);
    verify(userRepository, never()).save(any());
    verifyNoInteractions(partnerRepository);
  }

  @Test
  @DisplayName("listPartners returns paged mapped delivery partners")
  void listPartnersSuccess() {
    Pageable pageable = PageRequest.of(0, 10);
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), true);
    DeliveryPartnerResponse response =
        new DeliveryPartnerResponse(20L, 10L, "Test User", "9876543210", "KA01AB1234", true);
    when(partnerRepository.search(true, pageable))
        .thenReturn(new PageImpl<>(List.of(partner), pageable, 1));
    when(deliveryMapper.toPartnerResponse(partner)).thenReturn(response);

    PageResponse<DeliveryPartnerResponse> page = service.listPartners(true, pageable);

    assertThat(page.content()).containsExactly(response);
    assertThat(page.totalElements()).isEqualTo(1);
  }

  @Test
  @DisplayName("assign assigns packed order to available partner and marks partner unavailable")
  void assignSuccess() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), true);
    when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.empty());
    when(partnerRepository.findById(20L)).thenReturn(Optional.of(partner));
    when(deliveryRepository.save(any(Delivery.class)))
        .thenAnswer(inv -> withId(inv.getArgument(0, Delivery.class), 300L));
    DeliveryResponse expected = deliveryResponse(300L, 100L, DeliveryStatus.ASSIGNED);
    when(deliveryMapper.toResponse(any(Delivery.class))).thenReturn(expected);

    DeliveryResponse result = service.assign(new AssignDeliveryRequest(100L, 20L));

    assertThat(result).isEqualTo(expected);
    assertThat(partner.isAvailable()).isFalse();
    ArgumentCaptor<Delivery> captor = ArgumentCaptor.forClass(Delivery.class);
    verify(deliveryRepository).save(captor.capture());
    assertThat(captor.getValue().getStatus()).isEqualTo(DeliveryStatus.ASSIGNED);
    assertThat(captor.getValue().getAssignedAt()).isEqualTo(NOW);
  }

  @Test
  @DisplayName("assign fails when order does not exist")
  void assignOrderNotFound() {
    when(orderRepository.findById(100L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.assign(new AssignDeliveryRequest(100L, 20L)))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("assign fails when order is not PACKED")
  void assignOrderNotPacked() {
    Order order = orderInStatus(100L, user(1L, UserRole.USER, true), OrderStatus.CONFIRMED);
    when(orderRepository.findById(100L)).thenReturn(Optional.of(order));

    assertThatThrownBy(() -> service.assign(new AssignDeliveryRequest(100L, 20L)))
        .isInstanceOf(InvalidStateTransitionException.class);
    verifyNoInteractions(deliveryRepository, partnerRepository);
  }

  @Test
  @DisplayName("assign fails when order already has a delivery")
  void assignOrderAlreadyHasDelivery() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner existingPartner =
        partner(21L, user(11L, UserRole.DELIVERY_PARTNER, true), false);
    when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
    when(deliveryRepository.findByOrderId(100L))
        .thenReturn(Optional.of(new Delivery(order, existingPartner, NOW)));

    assertThatThrownBy(() -> service.assign(new AssignDeliveryRequest(100L, 20L)))
        .isInstanceOf(ResourceAlreadyExistsException.class);
    verifyNoInteractions(partnerRepository);
  }

  @Test
  @DisplayName("assign fails when delivery partner does not exist")
  void assignPartnerNotFound() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.empty());
    when(partnerRepository.findById(20L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.assign(new AssignDeliveryRequest(100L, 20L)))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("assign fails when partner is unavailable")
  void assignPartnerUnavailable() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner busyPartner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.empty());
    when(partnerRepository.findById(20L)).thenReturn(Optional.of(busyPartner));

    assertThatThrownBy(() -> service.assign(new AssignDeliveryRequest(100L, 20L)))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
    verify(deliveryRepository, never()).save(any());
  }

  @Test
  @DisplayName("assign fails when partner account is disabled")
  void assignPartnerDisabled() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner disabledPartner =
        partner(20L, user(10L, UserRole.DELIVERY_PARTNER, false), true);
    when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.empty());
    when(partnerRepository.findById(20L)).thenReturn(Optional.of(disabledPartner));

    assertThatThrownBy(() -> service.assign(new AssignDeliveryRequest(100L, 20L)))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
    verify(deliveryRepository, never()).save(any());
  }

  @Test
  @DisplayName("getByOrder returns mapped delivery when present")
  void getByOrderSuccess() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW), 300L);
    DeliveryResponse expected = deliveryResponse(300L, 100L, DeliveryStatus.ASSIGNED);
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.of(delivery));
    when(deliveryMapper.toResponse(delivery)).thenReturn(expected);

    assertThat(service.getByOrder(100L)).isEqualTo(expected);
  }

  @Test
  @DisplayName("getByOrder fails when order has no delivery")
  void getByOrderNotFound() {
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getByOrder(100L))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("listMine returns paged deliveries for partner")
  void listMineSuccess() {
    Pageable pageable = PageRequest.of(0, 5);
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW), 300L);
    DeliveryResponse response = deliveryResponse(300L, 100L, DeliveryStatus.ASSIGNED);
    when(partnerRepository.findByUserId(10L)).thenReturn(Optional.of(partner));
    when(deliveryRepository.findByPartnerId(20L, pageable))
        .thenReturn(new PageImpl<>(List.of(delivery), pageable, 1));
    when(deliveryMapper.toResponse(delivery)).thenReturn(response);

    PageResponse<DeliveryResponse> page = service.listMine(10L, pageable);

    assertThat(page.content()).containsExactly(response);
  }

  @Test
  @DisplayName("listMine fails when partner profile does not exist")
  void listMinePartnerNotFound() {
    when(partnerRepository.findByUserId(10L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.listMine(10L, PageRequest.of(0, 5)))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("updateStatus advances to PICKED_UP, trims note, and updates order status")
  void updateStatusPickedUpSuccess() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW.minusSeconds(60)), 300L);
    DeliveryResponse expected = deliveryResponse(300L, 100L, DeliveryStatus.PICKED_UP);
    when(partnerRepository.findByUserId(10L)).thenReturn(Optional.of(partner));
    when(deliveryRepository.findByIdAndPartnerId(300L, 20L)).thenReturn(Optional.of(delivery));
    when(deliveryMapper.toResponse(delivery)).thenReturn(expected);

    DeliveryResponse result =
        service.updateStatus(
            10L, 300L, new UpdateDeliveryStatusRequest(DeliveryStatus.PICKED_UP, "  Left store "));

    assertThat(result).isEqualTo(expected);
    assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PICKED_UP);
    assertThat(delivery.getPickedUpAt()).isEqualTo(NOW);
    assertThat(delivery.getEvents().getLast().getNote()).isEqualTo("Left store");
    assertThat(partner.isAvailable()).isFalse();
    verify(orderService).advanceForDelivery(100L, OrderStatus.OUT_FOR_DELIVERY);
  }

  @Test
  @DisplayName("updateStatus advances to DELIVERED with default note and frees partner")
  void updateStatusDeliveredSuccess() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW.minusSeconds(120)), 300L);
    delivery.advance(DeliveryStatus.PICKED_UP, "Picked up", NOW.minusSeconds(60));
    DeliveryResponse expected = deliveryResponse(300L, 100L, DeliveryStatus.DELIVERED);
    when(partnerRepository.findByUserId(10L)).thenReturn(Optional.of(partner));
    when(deliveryRepository.findByIdAndPartnerId(300L, 20L)).thenReturn(Optional.of(delivery));
    when(deliveryMapper.toResponse(delivery)).thenReturn(expected);

    DeliveryResponse result =
        service.updateStatus(
            10L, 300L, new UpdateDeliveryStatusRequest(DeliveryStatus.DELIVERED, "   "));

    assertThat(result).isEqualTo(expected);
    assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.DELIVERED);
    assertThat(delivery.getDeliveredAt()).isEqualTo(NOW);
    assertThat(delivery.getEvents().getLast().getNote()).isEqualTo("Delivered");
    assertThat(partner.isAvailable()).isTrue();
    verify(orderService).advanceForDelivery(100L, OrderStatus.DELIVERED);
  }

  @Test
  @DisplayName("updateStatus rejects partner-disallowed status such as CANCELLED")
  void updateStatusRejectsCancelledByPartner() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW), 300L);
    when(partnerRepository.findByUserId(10L)).thenReturn(Optional.of(partner));
    when(deliveryRepository.findByIdAndPartnerId(300L, 20L)).thenReturn(Optional.of(delivery));

    assertThatThrownBy(
            () ->
                service.updateStatus(
                    10L, 300L, new UpdateDeliveryStatusRequest(DeliveryStatus.CANCELLED, "nope")))
        .isInstanceOf(InvalidStateTransitionException.class);
    verifyNoInteractions(orderService);
  }

  @Test
  @DisplayName("updateStatus rejects invalid transition from ASSIGNED directly to DELIVERED")
  void updateStatusRejectsInvalidTransition() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW), 300L);
    when(partnerRepository.findByUserId(10L)).thenReturn(Optional.of(partner));
    when(deliveryRepository.findByIdAndPartnerId(300L, 20L)).thenReturn(Optional.of(delivery));

    assertThatThrownBy(
            () ->
                service.updateStatus(
                    10L, 300L, new UpdateDeliveryStatusRequest(DeliveryStatus.DELIVERED, null)))
        .isInstanceOf(InvalidStateTransitionException.class);
    assertThat(partner.isAvailable()).isFalse();
    verifyNoInteractions(orderService);
  }

  @Test
  @DisplayName("updateStatus fails when delivery does not belong to partner")
  void updateStatusDeliveryNotFound() {
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    when(partnerRepository.findByUserId(10L)).thenReturn(Optional.of(partner));
    when(deliveryRepository.findByIdAndPartnerId(300L, 20L)).thenReturn(Optional.empty());

    assertThatThrownBy(
            () ->
                service.updateStatus(
                    10L, 300L, new UpdateDeliveryStatusRequest(DeliveryStatus.PICKED_UP, null)))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("trackMine returns delivery for owning customer")
  void trackMineSuccess() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW), 300L);
    DeliveryResponse expected = deliveryResponse(300L, 100L, DeliveryStatus.ASSIGNED);
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.of(delivery));
    when(deliveryMapper.toResponse(delivery)).thenReturn(expected);

    assertThat(service.trackMine(1L, 100L)).isEqualTo(expected);
  }

  @Test
  @DisplayName("trackMine hides delivery belonging to another customer")
  void trackMineDifferentCustomer() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW), 300L);
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.of(delivery));

    assertThatThrownBy(() -> service.trackMine(999L, 100L))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("cancelForOrder cancels ASSIGNED delivery and frees partner")
  void cancelForOrderAssigned() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW.minusSeconds(60)), 300L);
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.of(delivery));

    service.cancelForOrder(100L);

    assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
    assertThat(partner.isAvailable()).isTrue();
  }

  @Test
  @DisplayName("cancelForOrder ignores PICKED_UP delivery that can no longer be cancelled")
  void cancelForOrderPickedUpIsNoOp() {
    Order order = packedOrder(100L, user(1L, UserRole.USER, true));
    DeliveryPartner partner = partner(20L, user(10L, UserRole.DELIVERY_PARTNER, true), false);
    Delivery delivery = withId(new Delivery(order, partner, NOW.minusSeconds(120)), 300L);
    delivery.advance(DeliveryStatus.PICKED_UP, "Picked up", NOW.minusSeconds(60));
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.of(delivery));

    service.cancelForOrder(100L);

    assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PICKED_UP);
    assertThat(partner.isAvailable()).isFalse();
  }

  @Test
  @DisplayName("cancelForOrder is a no-op when order has no delivery")
  void cancelForOrderMissingDelivery() {
    when(deliveryRepository.findByOrderId(100L)).thenReturn(Optional.empty());

    service.cancelForOrder(100L);

    verify(deliveryRepository).findByOrderId(100L);
  }

  private static User user(long id, UserRole role, boolean enabled) {
    User u =
        withId(
            User.builder()
                .firstName("Test")
                .lastName("User")
                .email("user" + id + "@example.com")
                .phone("9876543210")
                .passwordHash("hash")
                .role(role)
                .build(),
            id);
    u.setEnabled(enabled);
    return u;
  }

  private static DeliveryPartner partner(long id, User user, boolean available) {
    DeliveryPartner p = withId(new DeliveryPartner(user, "KA01AB1234"), id);
    p.setAvailable(available);
    return p;
  }

  private static Order packedOrder(long id, User customer) {
    return orderInStatus(id, customer, OrderStatus.PACKED);
  }

  private static Order orderInStatus(long id, User customer, OrderStatus target) {
    Order order =
        withId(
            Order.builder()
                .orderNumber("ZPT-20261215-" + id)
                .user(customer)
                .recipientName("Customer")
                .deliveryAddress("123 Main St")
                .contactNumber("9876543210")
                .paymentDueAt(NOW.plusSeconds(900))
                .build(),
            id);
    if (target == OrderStatus.PENDING_PAYMENT) {
      return order;
    }
    order.transitionTo(OrderStatus.PAYMENT_SUCCESS, NOW);
    if (target == OrderStatus.PAYMENT_SUCCESS) {
      return order;
    }
    order.transitionTo(OrderStatus.CONFIRMED, NOW);
    if (target == OrderStatus.CONFIRMED) {
      return order;
    }
    order.transitionTo(OrderStatus.PACKED, NOW);
    return order;
  }

  private static DeliveryResponse deliveryResponse(Long id, Long orderId, DeliveryStatus status) {
    return new DeliveryResponse(
        id,
        orderId,
        "ZPT-20261215-" + orderId,
        "123 Main St",
        "Test User",
        "9876543210",
        status,
        NOW,
        null,
        null,
        List.of());
  }
}

package com.zepto.vendor.service.impl;

import static com.zepto.support.Entities.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.zepto.auth.service.RefreshTokenService;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InvalidStateTransitionException;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.product.repository.ProductRepository;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import com.zepto.vendor.dto.VendorRegisterRequest;
import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.event.VendorStatusChangedEvent;
import com.zepto.vendor.mapper.VendorMapper;
import com.zepto.vendor.repository.VendorRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Unit tests for {@link VendorServiceImpl} and {@link AdminVendorServiceImpl}. */
@ExtendWith(MockitoExtension.class)
class VendorServicesImplTest {

  private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");

  @Mock private VendorRepository vendorRepository;
  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private ProductRepository productRepository;
  @Mock private RefreshTokenService refreshTokenService;
  @Mock private VendorMapper vendorMapper;
  @Mock private ApplicationEventPublisher events;

  /** Unit tests for {@link VendorServiceImpl}. */
  @Nested
  class VendorServiceTests {

    private VendorServiceImpl service;

    @BeforeEach
    void setUp() {
      service =
          new VendorServiceImpl(vendorRepository, userRepository, passwordEncoder, vendorMapper);
    }

    @Test
    @DisplayName("register creates VENDOR user and PENDING shop when all fields are unique")
    void registerSuccess() {
      VendorRegisterRequest request =
          new VendorRegisterRequest(
              " Asha ",
              " Rao ",
              " Asha@Shop.IN ",
              "9876543210",
              "Pass@123",
              " Fresh Basket ",
              "27ABCDE1234F1Z5",
              "ABCDE1234F",
              BusinessType.GROCERY);
      when(userRepository.existsByEmail("asha@shop.in")).thenReturn(false);
      when(userRepository.existsByPhone("9876543210")).thenReturn(false);
      when(vendorRepository.existsByGstNumber("27ABCDE1234F1Z5")).thenReturn(false);
      when(vendorRepository.existsByPanNumber("ABCDE1234F")).thenReturn(false);
      when(passwordEncoder.encode("Pass@123")).thenReturn("encoded");
      when(userRepository.save(any(User.class)))
          .thenAnswer(inv -> withId(inv.getArgument(0, User.class), 11L));
      when(vendorRepository.save(any(Vendor.class)))
          .thenAnswer(inv -> withId(inv.getArgument(0, Vendor.class), 22L));
      VendorResponse expected = vendorResponse(22L, VendorStatus.PENDING, null);
      when(vendorMapper.toResponse(any(Vendor.class))).thenReturn(expected);

      VendorResponse result = service.register(request);

      assertThat(result).isEqualTo(expected);
      ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
      verify(userRepository).save(userCaptor.capture());
      assertThat(userCaptor.getValue().getEmail()).isEqualTo("asha@shop.in");
      assertThat(userCaptor.getValue().getRole()).isEqualTo(UserRole.VENDOR);

      ArgumentCaptor<Vendor> vendorCaptor = ArgumentCaptor.forClass(Vendor.class);
      verify(vendorRepository).save(vendorCaptor.capture());
      assertThat(vendorCaptor.getValue().getShopName()).isEqualTo("Fresh Basket");
      assertThat(vendorCaptor.getValue().getPanNumber()).isEqualTo("ABCDE1234F");
      assertThat(vendorCaptor.getValue().getStatus()).isEqualTo(VendorStatus.PENDING);
    }

    @Test
    @DisplayName("register stores null PAN and skips PAN check when PAN is blank")
    void registerBlankPan() {
      VendorRegisterRequest request =
          new VendorRegisterRequest(
              "Asha",
              "Rao",
              "asha@shop.in",
              "9876543210",
              "Pass@123",
              "Fresh Basket",
              "27ABCDE1234F1Z5",
              "   ",
              BusinessType.GROCERY);
      when(userRepository.existsByEmail("asha@shop.in")).thenReturn(false);
      when(userRepository.existsByPhone("9876543210")).thenReturn(false);
      when(vendorRepository.existsByGstNumber("27ABCDE1234F1Z5")).thenReturn(false);
      when(passwordEncoder.encode("Pass@123")).thenReturn("encoded");
      when(userRepository.save(any(User.class)))
          .thenAnswer(inv -> withId(inv.getArgument(0, User.class), 11L));
      when(vendorRepository.save(any(Vendor.class)))
          .thenAnswer(inv -> withId(inv.getArgument(0, Vendor.class), 22L));
      when(vendorMapper.toResponse(any(Vendor.class)))
          .thenReturn(vendorResponse(22L, VendorStatus.PENDING, null));

      service.register(request);

      verify(vendorRepository, never()).existsByPanNumber(any());
      ArgumentCaptor<Vendor> vendorCaptor = ArgumentCaptor.forClass(Vendor.class);
      verify(vendorRepository).save(vendorCaptor.capture());
      assertThat(vendorCaptor.getValue().getPanNumber()).isNull();
    }

    @Test
    @DisplayName("register rejects duplicate email")
    void registerDuplicateEmail() {
      VendorRegisterRequest request = registerRequest("asha@shop.in", "9876543210");
      when(userRepository.existsByEmail("asha@shop.in")).thenReturn(true);

      assertThatThrownBy(() -> service.register(request))
          .isInstanceOf(ResourceAlreadyExistsException.class);
      verify(userRepository, never()).save(any());
      verifyNoInteractions(vendorRepository);
    }

    @Test
    @DisplayName("register rejects duplicate phone")
    void registerDuplicatePhone() {
      VendorRegisterRequest request = registerRequest("asha@shop.in", "9876543210");
      when(userRepository.existsByEmail("asha@shop.in")).thenReturn(false);
      when(userRepository.existsByPhone("9876543210")).thenReturn(true);

      assertThatThrownBy(() -> service.register(request))
          .isInstanceOf(ResourceAlreadyExistsException.class);
      verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("register rejects duplicate GST number")
    void registerDuplicateGst() {
      VendorRegisterRequest request = registerRequest("asha@shop.in", "9876543210");
      when(userRepository.existsByEmail("asha@shop.in")).thenReturn(false);
      when(userRepository.existsByPhone("9876543210")).thenReturn(false);
      when(vendorRepository.existsByGstNumber("27ABCDE1234F1Z5")).thenReturn(true);

      assertThatThrownBy(() -> service.register(request))
          .isInstanceOf(ResourceAlreadyExistsException.class);
      verify(vendorRepository, never()).save(any());
    }

    @Test
    @DisplayName("register rejects duplicate PAN number")
    void registerDuplicatePan() {
      VendorRegisterRequest request = registerRequest("asha@shop.in", "9876543210");
      when(userRepository.existsByEmail("asha@shop.in")).thenReturn(false);
      when(userRepository.existsByPhone("9876543210")).thenReturn(false);
      when(vendorRepository.existsByGstNumber("27ABCDE1234F1Z5")).thenReturn(false);
      when(vendorRepository.existsByPanNumber("ABCDE1234F")).thenReturn(true);

      assertThatThrownBy(() -> service.register(request))
          .isInstanceOf(ResourceAlreadyExistsException.class);
      verify(vendorRepository, never()).save(any());
    }

    @Test
    @DisplayName("getMine returns mapped vendor profile")
    void getMineSuccess() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.APPROVED);
      VendorResponse expected = vendorResponse(22L, VendorStatus.APPROVED, null);
      when(vendorRepository.findByUserId(11L)).thenReturn(Optional.of(vendor));
      when(vendorMapper.toResponse(vendor)).thenReturn(expected);

      assertThat(service.getMine(11L)).isEqualTo(expected);
    }

    @Test
    @DisplayName("getMine throws ResourceNotFoundException when account has no vendor profile")
    void getMineNotFound() {
      when(vendorRepository.findByUserId(11L)).thenReturn(Optional.empty());

      assertThatThrownBy(() -> service.getMine(11L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("requireActiveVendor returns vendor when approved and not deleted")
    void requireActiveVendorSuccess() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.APPROVED);
      when(vendorRepository.findByUserId(11L)).thenReturn(Optional.of(vendor));

      assertThat(service.requireActiveVendor(11L)).isSameAs(vendor);
    }

    @Test
    @DisplayName("requireActiveVendor fails with VENDOR_NOT_APPROVED when vendor is pending")
    void requireActiveVendorPending() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.PENDING);
      when(vendorRepository.findByUserId(11L)).thenReturn(Optional.of(vendor));

      assertThatThrownBy(() -> service.requireActiveVendor(11L))
          .isInstanceOf(BusinessException.class)
          .extracting(e -> ((BusinessException) e).getErrorCode())
          .isEqualTo(ErrorCode.VENDOR_NOT_APPROVED);
    }

    @Test
    @DisplayName("requireActiveVendor fails with VENDOR_NOT_APPROVED when vendor is soft-deleted")
    void requireActiveVendorDeleted() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.APPROVED);
      vendor.setDeletedAt(NOW);
      when(vendorRepository.findByUserId(11L)).thenReturn(Optional.of(vendor));

      assertThatThrownBy(() -> service.requireActiveVendor(11L))
          .isInstanceOf(BusinessException.class)
          .extracting(e -> ((BusinessException) e).getErrorCode())
          .isEqualTo(ErrorCode.VENDOR_NOT_APPROVED);
    }

    @Test
    @DisplayName("requireActiveVendor throws ResourceNotFoundException when profile missing")
    void requireActiveVendorNotFound() {
      when(vendorRepository.findByUserId(11L)).thenReturn(Optional.empty());

      assertThatThrownBy(() -> service.requireActiveVendor(11L))
          .isInstanceOf(ResourceNotFoundException.class);
    }
  }

  /** Unit tests for {@link AdminVendorServiceImpl}. */
  @Nested
  class AdminVendorServiceTests {

    private AdminVendorServiceImpl service;

    @BeforeEach
    void setUp() {
      service =
          new AdminVendorServiceImpl(
              vendorRepository,
              userRepository,
              productRepository,
              refreshTokenService,
              vendorMapper,
              events,
              Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("list returns paged vendors filtered by status")
    void listSuccess() {
      Pageable pageable = PageRequest.of(0, 10);
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.PENDING);
      VendorResponse response = vendorResponse(22L, VendorStatus.PENDING, null);
      when(vendorRepository.search(VendorStatus.PENDING, pageable))
          .thenReturn(new PageImpl<>(List.of(vendor), pageable, 1));
      when(vendorMapper.toResponse(vendor)).thenReturn(response);

      PageResponse<VendorResponse> page = service.list(VendorStatus.PENDING, pageable);

      assertThat(page.content()).containsExactly(response);
      assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("get returns non-deleted vendor")
    void getSuccess() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.PENDING);
      VendorResponse expected = vendorResponse(22L, VendorStatus.PENDING, null);
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));
      when(vendorMapper.toResponse(vendor)).thenReturn(expected);

      assertThat(service.get(22L)).isEqualTo(expected);
    }

    @Test
    @DisplayName("get throws ResourceNotFoundException for soft-deleted vendor")
    void getSoftDeleted() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.APPROVED);
      vendor.setDeletedAt(NOW);
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));

      assertThatThrownBy(() -> service.get(22L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("approve transitions PENDING vendor to APPROVED and publishes event")
    void approveSuccess() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.PENDING);
      User admin = user(1L, UserRole.ADMIN);
      VendorResponse expected = vendorResponse(22L, VendorStatus.APPROVED, null);
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));
      when(userRepository.getReferenceById(1L)).thenReturn(admin);
      when(vendorMapper.toResponse(vendor)).thenReturn(expected);

      VendorResponse result = service.approve(1L, 22L);

      assertThat(result).isEqualTo(expected);
      assertThat(vendor.getStatus()).isEqualTo(VendorStatus.APPROVED);
      assertThat(vendor.getApprovedBy()).isSameAs(admin);
      assertThat(vendor.getApprovedAt()).isEqualTo(NOW);
      assertThat(vendor.getRejectionReason()).isNull();
      verify(events)
          .publishEvent(
              new VendorStatusChangedEvent(
                  22L, "user11@shop.in", "Fresh Basket", VendorStatus.APPROVED, null));
    }

    @Test
    @DisplayName("approve rejects invalid transition from APPROVED to APPROVED")
    void approveInvalidTransition() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.APPROVED);
      User admin = user(1L, UserRole.ADMIN);
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));
      when(userRepository.getReferenceById(1L)).thenReturn(admin);

      assertThatThrownBy(() -> service.approve(1L, 22L))
          .isInstanceOf(InvalidStateTransitionException.class);
      verifyNoInteractions(events);
    }

    @Test
    @DisplayName("reject transitions PENDING vendor to REJECTED with reason and publishes event")
    void rejectSuccess() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.PENDING);
      User admin = user(1L, UserRole.ADMIN);
      VendorResponse expected = vendorResponse(22L, VendorStatus.REJECTED, "Invalid GST");
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));
      when(userRepository.getReferenceById(1L)).thenReturn(admin);
      when(vendorMapper.toResponse(vendor)).thenReturn(expected);

      VendorResponse result = service.reject(1L, 22L, "Invalid GST");

      assertThat(result).isEqualTo(expected);
      assertThat(vendor.getStatus()).isEqualTo(VendorStatus.REJECTED);
      assertThat(vendor.getRejectionReason()).isEqualTo("Invalid GST");
      verify(events)
          .publishEvent(
              new VendorStatusChangedEvent(
                  22L, "user11@shop.in", "Fresh Basket", VendorStatus.REJECTED, "Invalid GST"));
    }

    @Test
    @DisplayName("reject with null reason records null reason on rejected vendor")
    void rejectMissingReason() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.PENDING);
      User admin = user(1L, UserRole.ADMIN);
      VendorResponse expected = vendorResponse(22L, VendorStatus.REJECTED, null);
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));
      when(userRepository.getReferenceById(1L)).thenReturn(admin);
      when(vendorMapper.toResponse(vendor)).thenReturn(expected);

      service.reject(1L, 22L, null);

      assertThat(vendor.getStatus()).isEqualTo(VendorStatus.REJECTED);
      assertThat(vendor.getRejectionReason()).isNull();
      verify(events)
          .publishEvent(
              new VendorStatusChangedEvent(
                  22L, "user11@shop.in", "Fresh Basket", VendorStatus.REJECTED, null));
    }

    @Test
    @DisplayName("reject fails when vendor is already APPROVED")
    void rejectInvalidTransition() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.APPROVED);
      User admin = user(1L, UserRole.ADMIN);
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));
      when(userRepository.getReferenceById(1L)).thenReturn(admin);

      assertThatThrownBy(() -> service.reject(1L, 22L, "Too late"))
          .isInstanceOf(InvalidStateTransitionException.class);
      verifyNoInteractions(events);
    }

    @Test
    @DisplayName("suspend suspends APPROVED vendor, publishes event, and deactivates products")
    void suspendSuccess() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.APPROVED);
      User admin = user(1L, UserRole.ADMIN);
      VendorResponse expected = vendorResponse(22L, VendorStatus.SUSPENDED, "Policy breach");
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));
      when(userRepository.getReferenceById(1L)).thenReturn(admin);
      when(vendorMapper.toResponse(vendor)).thenReturn(expected);
      when(productRepository.deactivateByVendor(22L)).thenReturn(3);

      VendorResponse result = service.suspend(1L, 22L, "Policy breach");

      assertThat(result).isEqualTo(expected);
      assertThat(vendor.getStatus()).isEqualTo(VendorStatus.SUSPENDED);
      assertThat(vendor.getRejectionReason()).isEqualTo("Policy breach");
      verify(productRepository).deactivateByVendor(22L);
      verify(events)
          .publishEvent(
              new VendorStatusChangedEvent(
                  22L, "user11@shop.in", "Fresh Basket", VendorStatus.SUSPENDED, "Policy breach"));
    }

    @Test
    @DisplayName("suspend fails on PENDING vendor and does not deactivate products")
    void suspendInvalidTransition() {
      Vendor vendor = vendor(22L, user(11L, UserRole.VENDOR), VendorStatus.PENDING);
      User admin = user(1L, UserRole.ADMIN);
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));
      when(userRepository.getReferenceById(1L)).thenReturn(admin);

      assertThatThrownBy(() -> service.suspend(1L, 22L, "Reason"))
          .isInstanceOf(InvalidStateTransitionException.class);
      verifyNoInteractions(productRepository, events);
    }

    @Test
    @DisplayName("delete soft-deletes vendor, disables user, revokes tokens, and hides products")
    void deleteSuccess() {
      User owner = user(11L, UserRole.VENDOR);
      Vendor vendor = vendor(22L, owner, VendorStatus.APPROVED);
      when(vendorRepository.findById(22L)).thenReturn(Optional.of(vendor));

      service.delete(1L, 22L);

      assertThat(vendor.getDeletedAt()).isEqualTo(NOW);
      assertThat(owner.isEnabled()).isFalse();
      verify(refreshTokenService).revokeAll(11L);
      verify(productRepository).deactivateByVendor(22L);
    }

    @Test
    @DisplayName("delete throws ResourceNotFoundException when vendor does not exist")
    void deleteNotFound() {
      when(vendorRepository.findById(22L)).thenReturn(Optional.empty());

      assertThatThrownBy(() -> service.delete(1L, 22L))
          .isInstanceOf(ResourceNotFoundException.class);
      verifyNoInteractions(refreshTokenService, productRepository);
    }
  }

  private static VendorRegisterRequest registerRequest(String email, String phone) {
    return new VendorRegisterRequest(
        "Asha",
        "Rao",
        email,
        phone,
        "Pass@123",
        "Fresh Basket",
        "27ABCDE1234F1Z5",
        "ABCDE1234F",
        BusinessType.GROCERY);
  }

  private static User user(long id, UserRole role) {
    return withId(
        User.builder()
            .firstName("Asha")
            .lastName("Rao")
            .email("user" + id + "@shop.in")
            .phone("9876543210")
            .passwordHash("hash")
            .role(role)
            .build(),
        id);
  }

  private static Vendor vendor(long id, User owner, VendorStatus status) {
    Vendor v =
        withId(
            Vendor.builder()
                .shopName("Fresh Basket")
                .gstNumber("27ABCDE1234F1Z5")
                .panNumber("ABCDE1234F")
                .businessType(BusinessType.GROCERY)
                .user(owner)
                .build(),
            id);
    User admin = user(99L, UserRole.ADMIN);
    if (status == VendorStatus.APPROVED) {
      v.changeStatus(VendorStatus.APPROVED, null, admin, NOW.minusSeconds(60));
    } else if (status == VendorStatus.REJECTED) {
      v.changeStatus(VendorStatus.REJECTED, "Rejected", admin, NOW.minusSeconds(60));
    } else if (status == VendorStatus.SUSPENDED) {
      v.changeStatus(VendorStatus.APPROVED, null, admin, NOW.minusSeconds(120));
      v.changeStatus(VendorStatus.SUSPENDED, "Suspended", admin, NOW.minusSeconds(60));
    }
    return v;
  }

  private static VendorResponse vendorResponse(long id, VendorStatus status, String reason) {
    return new VendorResponse(
        id,
        "Fresh Basket",
        "27ABCDE1234F1Z5",
        "ABCDE1234F",
        BusinessType.GROCERY,
        status,
        reason,
        "Asha Rao",
        "user11@shop.in",
        "9876543210",
        status == VendorStatus.APPROVED ? NOW : null,
        NOW);
  }
}

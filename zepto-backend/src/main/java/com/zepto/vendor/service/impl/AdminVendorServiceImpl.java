package com.zepto.vendor.service.impl;

import com.zepto.auth.service.RefreshTokenService;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.product.repository.ProductRepository;
import com.zepto.user.entity.User;
import com.zepto.user.repository.UserRepository;
import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.event.VendorStatusChangedEvent;
import com.zepto.vendor.mapper.VendorMapper;
import com.zepto.vendor.repository.VendorRepository;
import com.zepto.vendor.service.AdminVendorService;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link AdminVendorService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminVendorServiceImpl implements AdminVendorService {

  private final VendorRepository vendorRepository;
  private final UserRepository userRepository;
  private final ProductRepository productRepository;
  private final RefreshTokenService refreshTokenService;
  private final VendorMapper vendorMapper;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<VendorResponse> list(VendorStatus status, Pageable pageable) {
    return PageResponse.from(vendorRepository.search(status, pageable), vendorMapper::toResponse);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public VendorResponse get(Long vendorId) {
    return vendorMapper.toResponse(load(vendorId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public VendorResponse approve(Long adminId, Long vendorId) {
    return change(adminId, vendorId, VendorStatus.APPROVED, null);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public VendorResponse reject(Long adminId, Long vendorId, String reason) {
    return change(adminId, vendorId, VendorStatus.REJECTED, reason);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public VendorResponse suspend(Long adminId, Long vendorId, String reason) {
    VendorResponse response = change(adminId, vendorId, VendorStatus.SUSPENDED, reason);
    int deactivated = productRepository.deactivateByVendor(vendorId);
    log.info("Deactivated {} product(s) of suspended vendor {}", deactivated, vendorId);
    return response;
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void delete(Long adminId, Long vendorId) {
    Vendor vendor = load(vendorId);
    Instant now = clock.instant();
    vendor.setDeletedAt(now);
    vendor.getUser().setEnabled(false);
    refreshTokenService.revokeAll(vendor.getUser().getId());
    productRepository.deactivateByVendor(vendorId);
    log.info("Admin {} deleted vendor {}", adminId, vendorId);
  }

  /**
   * Applies a status change and publishes the notification event.
   *
   * @param adminId acting administrator
   * @param vendorId vendor id
   * @param next target status
   * @param reason reason, may be {@code null}
   * @return the updated vendor
   */
  private VendorResponse change(Long adminId, Long vendorId, VendorStatus next, String reason) {
    Vendor vendor = load(vendorId);
    User admin = userRepository.getReferenceById(adminId);
    vendor.changeStatus(next, reason, admin, clock.instant());
    log.info("Admin {} moved vendor {} to {}", adminId, vendorId, next);
    events.publishEvent(
        new VendorStatusChangedEvent(
            vendor.getId(), vendor.getUser().getEmail(), vendor.getShopName(), next, reason));
    return vendorMapper.toResponse(vendor);
  }

  /**
   * Loads a non-deleted vendor or fails with 404.
   *
   * @param vendorId vendor id
   * @return the vendor
   */
  private Vendor load(Long vendorId) {
    return vendorRepository
        .findById(vendorId)
        .filter(v -> v.getDeletedAt() == null)
        .orElseThrow(() -> ResourceNotFoundException.of("Vendor", vendorId));
  }
}

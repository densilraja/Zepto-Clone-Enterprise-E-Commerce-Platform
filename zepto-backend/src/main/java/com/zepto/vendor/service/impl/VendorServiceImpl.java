package com.zepto.vendor.service.impl;

import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.logging.MaskingUtils;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import com.zepto.vendor.dto.VendorRegisterRequest;
import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.mapper.VendorMapper;
import com.zepto.vendor.repository.VendorRepository;
import com.zepto.vendor.service.VendorService;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link VendorService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class VendorServiceImpl implements VendorService {

  private final VendorRepository vendorRepository;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final VendorMapper vendorMapper;

  /** {@inheritDoc} */
  @Override
  @Transactional
  public VendorResponse register(VendorRegisterRequest request) {
    String email = request.email().trim().toLowerCase(Locale.ROOT);
    String pan =
        request.panNumber() == null || request.panNumber().isBlank() ? null : request.panNumber();
    ensureUnique(email, request.phone(), request.gstNumber(), pan);
    User user =
        userRepository.save(
            User.builder()
                .firstName(request.firstName().trim())
                .lastName(request.lastName().trim())
                .email(email)
                .phone(request.phone())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(UserRole.VENDOR)
                .build());
    Vendor vendor =
        vendorRepository.save(
            Vendor.builder()
                .shopName(request.shopName().trim())
                .gstNumber(request.gstNumber())
                .panNumber(pan)
                .businessType(request.businessType())
                .user(user)
                .build());
    log.info("Vendor {} registered by {}", vendor.getId(), MaskingUtils.maskEmail(email));
    return vendorMapper.toResponse(vendor);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public VendorResponse getMine(Long userId) {
    return vendorMapper.toResponse(
        vendorRepository
            .findByUserId(userId)
            .orElseThrow(
                () -> new ResourceNotFoundException("No vendor profile for this account")));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Vendor requireActiveVendor(Long userId) {
    Vendor vendor =
        vendorRepository
            .findByUserId(userId)
            .orElseThrow(() -> new ResourceNotFoundException("No vendor profile for this account"));
    if (!vendor.isActive()) {
      throw new BusinessException(ErrorCode.VENDOR_NOT_APPROVED, "Vendor account is not active");
    }
    return vendor;
  }

  /**
   * Rejects registrations that reuse an email, phone, GSTIN or PAN.
   *
   * @param email normalised email
   * @param phone phone number
   * @param gst GSTIN
   * @param pan PAN, may be {@code null}
   */
  private void ensureUnique(String email, String phone, String gst, String pan) {
    if (userRepository.existsByEmail(email) || userRepository.existsByPhone(phone)) {
      throw new ResourceAlreadyExistsException(
          "An account with this email or phone already exists");
    }
    if (vendorRepository.existsByGstNumber(gst)) {
      throw new ResourceAlreadyExistsException("GST number is already registered");
    }
    if (pan != null && vendorRepository.existsByPanNumber(pan)) {
      throw new ResourceAlreadyExistsException("PAN is already registered");
    }
  }
}

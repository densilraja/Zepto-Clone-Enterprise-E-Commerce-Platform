package com.zepto.vendor.service;

import com.zepto.vendor.dto.VendorRegisterRequest;
import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.entity.Vendor;

/** Vendor registration and the lookups other modules use to enforce vendor ownership. */
public interface VendorService {

  /**
   * Registers a vendor account in {@code PENDING} state.
   *
   * @param request registration data
   * @return the pending vendor
   * @throws com.zepto.common.exception.ResourceAlreadyExistsException if the email, phone, GSTIN or
   *     PAN is already registered
   */
  VendorResponse register(VendorRegisterRequest request);

  /**
   * Returns the vendor owned by the current user.
   *
   * @param userId id from the security context
   * @return the vendor
   * @throws com.zepto.common.exception.ResourceNotFoundException if the user owns no vendor
   */
  VendorResponse getMine(Long userId);

  /**
   * Returns the approved, non-deleted vendor owned by a user; used before any vendor write.
   *
   * @param userId id from the security context
   * @return the vendor entity
   * @throws com.zepto.common.exception.BusinessException with {@code VENDOR_NOT_APPROVED} if the
   *     vendor is not active
   */
  Vendor requireActiveVendor(Long userId);
}

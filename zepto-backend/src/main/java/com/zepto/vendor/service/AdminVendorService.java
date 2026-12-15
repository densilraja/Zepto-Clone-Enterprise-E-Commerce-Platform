package com.zepto.vendor.service;

import com.zepto.common.web.PageResponse;
import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.entity.VendorStatus;
import org.springframework.data.domain.Pageable;

/** Vendor review and moderation by administrators. */
public interface AdminVendorService {

  /**
   * Lists vendors, optionally by status.
   *
   * @param status optional status filter
   * @param pageable page request
   * @return one page of vendors
   */
  PageResponse<VendorResponse> list(VendorStatus status, Pageable pageable);

  /**
   * Returns one vendor.
   *
   * @param vendorId vendor id
   * @return the vendor
   */
  VendorResponse get(Long vendorId);

  /**
   * Approves a pending, rejected or suspended vendor.
   *
   * @param adminId acting administrator
   * @param vendorId vendor id
   * @return the approved vendor
   * @throws com.zepto.common.exception.InvalidStateTransitionException if already approved
   */
  VendorResponse approve(Long adminId, Long vendorId);

  /**
   * Rejects a pending vendor.
   *
   * @param adminId acting administrator
   * @param vendorId vendor id
   * @param reason reason shown to the vendor
   * @return the rejected vendor
   */
  VendorResponse reject(Long adminId, Long vendorId, String reason);

  /**
   * Suspends an approved vendor and deactivates their products.
   *
   * @param adminId acting administrator
   * @param vendorId vendor id
   * @param reason reason shown to the vendor
   * @return the suspended vendor
   */
  VendorResponse suspend(Long adminId, Long vendorId, String reason);

  /**
   * Soft-deletes a vendor: hides it, disables the owner account and deactivates its products.
   *
   * @param adminId acting administrator
   * @param vendorId vendor id
   */
  void delete(Long adminId, Long vendorId);
}

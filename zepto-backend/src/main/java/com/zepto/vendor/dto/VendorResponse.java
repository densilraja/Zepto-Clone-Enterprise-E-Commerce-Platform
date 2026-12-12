package com.zepto.vendor.dto;

import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.VendorStatus;
import java.time.Instant;

/**
 * A vendor as seen by the vendor themself and by administrators.
 *
 * @param id vendor id
 * @param shopName shop display name
 * @param gstNumber GSTIN
 * @param panNumber PAN, may be {@code null}
 * @param businessType kind of business
 * @param status onboarding status
 * @param rejectionReason reason for rejection or suspension
 * @param ownerName owner's full name
 * @param email owner's email
 * @param phone owner's phone
 * @param approvedAt when the vendor was approved
 * @param createdAt when the vendor registered
 */
public record VendorResponse(
    Long id,
    String shopName,
    String gstNumber,
    String panNumber,
    BusinessType businessType,
    VendorStatus status,
    String rejectionReason,
    String ownerName,
    String email,
    String phone,
    Instant approvedAt,
    Instant createdAt) {}

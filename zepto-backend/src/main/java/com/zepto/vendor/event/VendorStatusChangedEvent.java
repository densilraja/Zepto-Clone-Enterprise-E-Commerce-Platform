package com.zepto.vendor.event;

import com.zepto.vendor.entity.VendorStatus;

/**
 * Published after a vendor is approved, rejected or suspended; drives the notification email.
 *
 * @param vendorId vendor id
 * @param email owner's email
 * @param shopName shop name
 * @param status new status
 * @param reason rejection or suspension reason, may be {@code null}
 */
public record VendorStatusChangedEvent(
    Long vendorId, String email, String shopName, VendorStatus status, String reason) {}

package com.zepto.vendor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Reason given when rejecting or suspending a vendor; shown to the vendor.
 *
 * @param reason why the vendor is rejected or suspended
 */
public record VendorDecisionRequest(@NotBlank @Size(max = 500) String reason) {}

package com.zepto.vendor.dto;

import com.zepto.common.validation.ValidationPatterns;
import com.zepto.vendor.entity.BusinessType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Vendor self-registration: creates a {@code VENDOR} account and a pending shop.
 *
 * @param firstName owner's given name
 * @param lastName owner's family name
 * @param email login email
 * @param phone 10-digit Indian mobile number
 * @param password password satisfying the password policy
 * @param shopName shop display name
 * @param gstNumber 15-character GSTIN
 * @param panNumber optional 10-character PAN
 * @param businessType kind of business
 */
public record VendorRegisterRequest(
    @NotBlank @Size(max = 50) String firstName,
    @NotBlank @Size(max = 50) String lastName,
    @NotBlank @Email @Size(max = 254) String email,
    @NotBlank
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE)
        String phone,
    @Schema(format = "password")
        @NotBlank
        @Pattern(
            regexp = ValidationPatterns.PASSWORD,
            message = ValidationPatterns.PASSWORD_MESSAGE)
        String password,
    @Schema(example = "Fresh Basket") @NotBlank @Size(max = 120) String shopName,
    @Schema(example = "27ABCDE1234F1Z5")
        @NotBlank
        @Pattern(regexp = ValidationPatterns.GSTIN, message = ValidationPatterns.GSTIN_MESSAGE)
        String gstNumber,
    @Schema(example = "ABCDE1234F")
        @Pattern(regexp = ValidationPatterns.PAN, message = ValidationPatterns.PAN_MESSAGE)
        String panNumber,
    @NotNull BusinessType businessType) {

  /**
   * Hides the password.
   *
   * @return a representation without the password
   */
  @Override
  public String toString() {
    return "VendorRegisterRequest[shopName=" + shopName + "]";
  }
}

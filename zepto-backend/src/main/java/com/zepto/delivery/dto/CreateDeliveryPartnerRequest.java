package com.zepto.delivery.dto;

import com.zepto.common.validation.ValidationPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Onboards a delivery partner (admin only).
 *
 * @param firstName given name
 * @param lastName family name
 * @param email login email
 * @param phone 10-digit Indian mobile number
 * @param password initial password
 * @param vehicleNumber vehicle registration number, for example {@code KA01AB1234}
 */
public record CreateDeliveryPartnerRequest(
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
    @Schema(example = "KA01AB1234")
        @NotBlank
        @Pattern(
            regexp = "^[A-Z]{2}\\d{1,2}[A-Z]{0,3}\\d{4}$",
            message = "must be a valid vehicle number")
        String vehicleNumber) {

  /**
   * Hides the password.
   *
   * @return a representation without the password
   */
  @Override
  public String toString() {
    return "CreateDeliveryPartnerRequest[vehicleNumber=" + vehicleNumber + "]";
  }
}

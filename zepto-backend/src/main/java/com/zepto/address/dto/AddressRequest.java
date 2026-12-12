package com.zepto.address.dto;

import com.zepto.address.entity.AddressType;
import com.zepto.common.validation.ValidationPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Create or update a delivery address.
 *
 * @param fullName recipient name
 * @param phoneNumber recipient's 10-digit mobile number
 * @param houseNumber flat or house number
 * @param street street
 * @param landmark optional landmark
 * @param city city
 * @param state state
 * @param pincode 6-digit PIN code
 * @param addressType label
 * @param defaultAddress make this the default address
 */
public record AddressRequest(
    @Schema(example = "Asha Verma") @NotBlank @Size(max = 100) String fullName,
    @Schema(example = "9876543210")
        @NotBlank
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE)
        String phoneNumber,
    @Schema(example = "Flat 4B") @NotBlank @Size(max = 150) String houseNumber,
    @Schema(example = "12th Main Road, Indiranagar") @NotBlank @Size(max = 255) String street,
    @Size(max = 255) String landmark,
    @Schema(example = "Bengaluru") @NotBlank @Size(max = 100) String city,
    @Schema(example = "Karnataka") @NotBlank @Size(max = 100) String state,
    @Schema(example = "560038")
        @NotBlank
        @Pattern(regexp = ValidationPatterns.PINCODE, message = ValidationPatterns.PINCODE_MESSAGE)
        String pincode,
    @NotNull AddressType addressType,
    boolean defaultAddress) {}

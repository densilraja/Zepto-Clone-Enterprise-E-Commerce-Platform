package com.zepto.address.dto;

import com.zepto.address.entity.AddressType;
import java.math.BigDecimal;

/**
 * A saved address.
 *
 * @param id address id
 * @param fullName recipient name
 * @param phoneNumber recipient phone
 * @param houseNumber flat or house number
 * @param street street
 * @param landmark landmark
 * @param city city
 * @param state state
 * @param pincode PIN code
 * @param addressType label
 * @param defaultAddress whether it is the default address
 * @param latitude optional GPS latitude
 * @param longitude optional GPS longitude
 */
public record AddressResponse(
    Long id,
    String fullName,
    String phoneNumber,
    String houseNumber,
    String street,
    String landmark,
    String city,
    String state,
    String pincode,
    AddressType addressType,
    boolean defaultAddress,
    BigDecimal latitude,
    BigDecimal longitude) {}

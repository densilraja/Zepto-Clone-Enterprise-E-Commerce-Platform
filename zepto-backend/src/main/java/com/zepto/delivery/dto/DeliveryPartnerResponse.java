package com.zepto.delivery.dto;

/**
 * A delivery partner.
 *
 * @param id partner id
 * @param userId account id
 * @param name full name
 * @param phone phone
 * @param vehicleNumber vehicle number
 * @param available whether the partner can take a delivery
 */
public record DeliveryPartnerResponse(
    Long id, Long userId, String name, String phone, String vehicleNumber, boolean available) {}

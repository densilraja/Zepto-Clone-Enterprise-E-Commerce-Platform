package com.zepto.delivery.dto;

import com.zepto.delivery.entity.DeliveryStatus;
import java.time.Instant;

/**
 * One tracking event.
 *
 * @param status status reached
 * @param note note
 * @param recordedAt time
 */
public record TrackingEventResponse(DeliveryStatus status, String note, Instant recordedAt) {}

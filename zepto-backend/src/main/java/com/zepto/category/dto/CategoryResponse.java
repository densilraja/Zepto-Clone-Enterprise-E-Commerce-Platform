package com.zepto.category.dto;

import java.time.Instant;

/**
 * A category.
 *
 * @param id category id
 * @param name name
 * @param description description
 * @param imageUrl image URL
 * @param active whether shoppers can see it
 * @param createdAt creation time
 * @param updatedAt last update time
 */
public record CategoryResponse(
    Long id,
    String name,
    String description,
    String imageUrl,
    boolean active,
    Instant createdAt,
    Instant updatedAt) {}

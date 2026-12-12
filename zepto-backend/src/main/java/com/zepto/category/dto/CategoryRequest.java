package com.zepto.category.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Create or update a category.
 *
 * @param name unique name
 * @param description optional description
 * @param imageUrl HTTPS or relative image URL
 * @param active whether shoppers can see it; defaults to {@code true}
 */
public record CategoryRequest(
    @Schema(example = "Fruits & Vegetables") @NotBlank @Size(max = 100) String name,
    @Size(max = 500) String description,
    @Schema(example = "https://cdn.example.com/categories/fruits.png")
        @NotBlank
        @Size(max = 500)
        @Pattern(regexp = "^(https://|/).*", message = "must be an https:// or relative URL")
        String imageUrl,
    Boolean active) {}

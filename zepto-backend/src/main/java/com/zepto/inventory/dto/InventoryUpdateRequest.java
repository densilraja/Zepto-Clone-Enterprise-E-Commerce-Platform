package com.zepto.inventory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Sets the stock of a product after a stock count.
 *
 * @param totalQuantity physical stock; cannot be below the reserved quantity
 * @param lowStockThreshold threshold for {@code LOW_STOCK}
 * @param warehouse warehouse code
 */
public record InventoryUpdateRequest(
    @Schema(example = "120") @NotNull @PositiveOrZero @Max(1_000_000) Integer totalQuantity,
    @Schema(example = "10") @NotNull @PositiveOrZero @Max(100_000) Integer lowStockThreshold,
    @Schema(example = "BLR-01") @NotBlank @Size(max = 100) String warehouse) {}

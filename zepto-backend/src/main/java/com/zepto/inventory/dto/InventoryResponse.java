package com.zepto.inventory.dto;

import com.zepto.inventory.entity.InventoryStatus;
import java.time.Instant;

/**
 * Stock of one product.
 *
 * @param id inventory id
 * @param productId product id
 * @param productName product name
 * @param totalQuantity physical stock
 * @param reservedQuantity units held for unpaid orders
 * @param availableQuantity units that can be ordered
 * @param lowStockThreshold low-stock threshold
 * @param warehouse warehouse code
 * @param status stock status
 * @param updatedAt last change
 */
public record InventoryResponse(
    Long id,
    Long productId,
    String productName,
    int totalQuantity,
    int reservedQuantity,
    int availableQuantity,
    int lowStockThreshold,
    String warehouse,
    InventoryStatus status,
    Instant updatedAt) {}

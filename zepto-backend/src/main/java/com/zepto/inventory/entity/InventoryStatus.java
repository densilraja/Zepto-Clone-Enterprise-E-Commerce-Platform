package com.zepto.inventory.entity;

/** Stock status derived from available quantity and the low-stock threshold. */
public enum InventoryStatus {
  /** Available quantity is above the low-stock threshold. */
  IN_STOCK,
  /** Available quantity is above zero but at or below the threshold. */
  LOW_STOCK,
  /** Nothing available. */
  OUT_OF_STOCK
}

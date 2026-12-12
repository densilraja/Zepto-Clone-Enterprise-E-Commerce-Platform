package com.zepto.inventory.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InsufficientStockException;
import com.zepto.product.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Stock of one product (table {@code inventory}).
 *
 * <p>{@code totalQuantity} is physical stock; {@code reservedQuantity} is held for orders that are
 * not paid yet. Invariants, also enforced by database check constraints: both are never negative
 * and {@code reserved <= total}. {@code status} is recomputed on every change. All stock movements
 * go through the methods below; see ADR 0004 for the locking strategy.
 */
@Getter
@Entity
@Table(name = "inventory")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inventory extends BaseEntity {

  /** Default threshold at which stock counts as low. */
  public static final int DEFAULT_LOW_STOCK_THRESHOLD = 10;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false, unique = true)
  private Product product;

  @Column(name = "total_quantity", nullable = false)
  private int totalQuantity;

  @Column(name = "reserved_quantity", nullable = false)
  private int reservedQuantity;

  @Column(name = "low_stock_threshold", nullable = false)
  private int lowStockThreshold;

  @Column(name = "warehouse", nullable = false, length = 100)
  private String warehouse;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private InventoryStatus status;

  /**
   * Creates an inventory record.
   *
   * @param product the product
   * @param totalQuantity initial stock, not negative
   * @param lowStockThreshold low-stock threshold, not negative
   * @param warehouse warehouse code
   */
  public Inventory(Product product, int totalQuantity, int lowStockThreshold, String warehouse) {
    this.product = product;
    this.totalQuantity = requireNonNegative(totalQuantity, "totalQuantity");
    this.lowStockThreshold = requireNonNegative(lowStockThreshold, "lowStockThreshold");
    this.warehouse = warehouse;
    refreshStatus();
  }

  /**
   * Returns the quantity that can still be ordered.
   *
   * @return total minus reserved
   */
  public int getAvailableQuantity() {
    return totalQuantity - reservedQuantity;
  }

  /**
   * Holds stock for an unpaid order.
   *
   * @param quantity units to hold, positive
   * @throws InsufficientStockException if not enough is available
   */
  public void reserve(int quantity) {
    requirePositive(quantity);
    if (quantity > getAvailableQuantity()) {
      throw new InsufficientStockException(product.getName(), quantity, getAvailableQuantity());
    }
    reservedQuantity += quantity;
    refreshStatus();
  }

  /**
   * Turns a reservation into a sale after payment: the units leave both reserved and total.
   *
   * @param quantity units sold, positive and not above the reservation
   */
  public void commit(int quantity) {
    requirePositive(quantity);
    requireReserved(quantity);
    reservedQuantity -= quantity;
    totalQuantity -= quantity;
    refreshStatus();
  }

  /**
   * Gives back held stock when an unpaid order is cancelled, fails or expires.
   *
   * @param quantity units to release, positive and not above the reservation
   */
  public void release(int quantity) {
    requirePositive(quantity);
    requireReserved(quantity);
    reservedQuantity -= quantity;
    refreshStatus();
  }

  /**
   * Adds sold units back to stock when a paid order is cancelled.
   *
   * @param quantity units returned, positive
   */
  public void restock(int quantity) {
    requirePositive(quantity);
    totalQuantity += quantity;
    refreshStatus();
  }

  /**
   * Sets physical stock and settings from a stock count.
   *
   * @param newTotal counted stock; must not be below the reserved quantity
   * @param threshold low-stock threshold
   * @param newWarehouse warehouse code
   */
  public void updateStock(int newTotal, int threshold, String newWarehouse) {
    requireNonNegative(newTotal, "totalQuantity");
    if (newTotal < reservedQuantity) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION,
          "Total quantity cannot be below the "
              + reservedQuantity
              + " unit(s) reserved for orders");
    }
    totalQuantity = newTotal;
    lowStockThreshold = requireNonNegative(threshold, "lowStockThreshold");
    warehouse = newWarehouse;
    refreshStatus();
  }

  /** Recomputes {@link #status} from available quantity and threshold. */
  private void refreshStatus() {
    int available = totalQuantity - reservedQuantity;
    if (available <= 0) {
      status = InventoryStatus.OUT_OF_STOCK;
    } else if (available <= lowStockThreshold) {
      status = InventoryStatus.LOW_STOCK;
    } else {
      status = InventoryStatus.IN_STOCK;
    }
  }

  /**
   * Checks that a reservation covers a quantity.
   *
   * @param quantity units
   */
  private void requireReserved(int quantity) {
    if (quantity > reservedQuantity) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION, "Cannot release more stock than is reserved");
    }
  }

  /**
   * Checks that a quantity is positive.
   *
   * @param quantity units
   */
  private static void requirePositive(int quantity) {
    if (quantity <= 0) {
      throw new BusinessException(ErrorCode.BUSINESS_RULE_VIOLATION, "Quantity must be positive");
    }
  }

  /**
   * Checks that a value is not negative.
   *
   * @param value the value
   * @param field field name for the message
   * @return the value
   */
  private static int requireNonNegative(int value, String field) {
    if (value < 0) {
      throw new BusinessException(ErrorCode.BUSINESS_RULE_VIOLATION, field + " cannot be negative");
    }
    return value;
  }
}

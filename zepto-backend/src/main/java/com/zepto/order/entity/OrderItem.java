package com.zepto.order.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.product.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * One line of an order (table {@code order_items}) with a snapshot of product name, vendor and unit
 * price at the time of purchase.
 */
@Getter
@Entity
@Table(name = "order_items")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderItem extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "order_id", nullable = false)
  private Order order;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private Product product;

  @Column(name = "product_name", nullable = false, length = 150)
  private String productName;

  /** Vendor that sold the product, or {@code null} for platform products. */
  @Column(name = "vendor_id")
  private Long vendorId;

  @Column(name = "quantity", nullable = false)
  private int quantity;

  /** Unit price paid. */
  @Column(name = "price", nullable = false, precision = 10, scale = 2)
  private BigDecimal price;

  @Column(name = "total_price", nullable = false, precision = 10, scale = 2)
  private BigDecimal totalPrice;

  /**
   * Creates a line.
   *
   * @param product product bought
   * @param productName name at purchase time
   * @param vendorId vendor id or {@code null}
   * @param quantity units
   * @param price unit price
   */
  @Builder
  public OrderItem(
      Product product, String productName, Long vendorId, int quantity, BigDecimal price) {
    this.product = product;
    this.productName = productName;
    this.vendorId = vendorId;
    this.quantity = quantity;
    this.price = price;
    this.totalPrice = price.multiply(BigDecimal.valueOf(quantity));
  }

  /**
   * Links the line to its order.
   *
   * @param owner the order
   */
  void attachTo(Order owner) {
    this.order = owner;
  }
}

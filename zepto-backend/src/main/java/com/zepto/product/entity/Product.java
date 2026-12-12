package com.zepto.product.entity;

import com.zepto.category.entity.Category;
import com.zepto.common.entity.BaseEntity;
import com.zepto.productimage.entity.ProductImage;
import com.zepto.vendor.entity.Vendor;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

/**
 * A sellable product (table {@code products}).
 *
 * <p>Stock is not stored here but in {@code inventory}. {@code vendor} is {@code null} for products
 * listed by the platform itself. Inactive or soft-deleted products cannot be added to a cart; order
 * lines keep a snapshot of name and price so history stays correct after changes.
 */
@Getter
@Setter
@Entity
@Table(name = "products")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends BaseEntity {

  @Column(name = "name", nullable = false, length = 150)
  private String name;

  @Column(name = "description", length = 1000)
  private String description;

  /** List price in rupees. */
  @Column(name = "price", nullable = false, precision = 10, scale = 2)
  private BigDecimal price;

  /** Optional sale price; must be lower than {@link #price} to apply. */
  @Column(name = "discount_price", precision = 10, scale = 2)
  private BigDecimal discountPrice;

  @Column(name = "brand", length = 100)
  private String brand;

  /** Pack size shown to shoppers, for example {@code 500 g}. */
  @Column(name = "unit", length = 50)
  private String unit;

  @Column(name = "active", nullable = false)
  private boolean active;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "category_id", nullable = false)
  private Category category;

  /** Owning vendor, or {@code null} for platform products. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "vendor_id")
  private Vendor vendor;

  /** Soft-delete marker. */
  @Column(name = "deleted_at")
  private Instant deletedAt;

  @BatchSize(size = 50)
  @OrderBy("sortOrder ASC, id ASC")
  @OneToMany(mappedBy = "product", fetch = FetchType.LAZY)
  private List<ProductImage> images = new ArrayList<>();

  /**
   * Creates an active product.
   *
   * @param name display name
   * @param description optional description
   * @param price list price
   * @param discountPrice optional sale price
   * @param brand optional brand
   * @param unit optional pack size
   * @param category category
   * @param vendor owning vendor, or {@code null}
   */
  @Builder
  @SuppressWarnings("checkstyle:ParameterNumber") // builder-only constructor
  public Product(
      String name,
      String description,
      BigDecimal price,
      BigDecimal discountPrice,
      String brand,
      String unit,
      Category category,
      Vendor vendor) {
    this.name = name;
    this.description = description;
    this.price = price;
    this.discountPrice = discountPrice;
    this.brand = brand;
    this.unit = unit;
    this.category = category;
    this.vendor = vendor;
    this.active = true;
  }

  /**
   * Returns the price a shopper pays per unit.
   *
   * @return the discount price when set and lower than the list price, otherwise the list price
   */
  public BigDecimal getEffectivePrice() {
    if (discountPrice != null && discountPrice.compareTo(price) < 0) {
      return discountPrice;
    }
    return price;
  }

  /**
   * Tells whether shoppers can buy the product.
   *
   * @return {@code true} if active, not deleted and its category is visible
   */
  public boolean isPurchasable() {
    return active && deletedAt == null && category.isVisible();
  }

  /**
   * Returns the images in display order.
   *
   * @return an unmodifiable view of the images
   */
  public List<ProductImage> getImages() {
    return Collections.unmodifiableList(images);
  }
}

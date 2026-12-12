package com.zepto.cart.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.product.entity.Product;
import com.zepto.user.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A customer's cart (table {@code cart}); one per user, created on first use.
 *
 * <p>Items hold only product and quantity: prices are always read from the product so the cart
 * never shows a stale price. Each product appears at most once.
 */
@Getter
@Entity
@Table(name = "cart")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cart extends BaseEntity {

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false, unique = true)
  private User user;

  @OrderBy("id ASC")
  @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<CartItem> items = new ArrayList<>();

  /** Coupon the customer applied; validated again at checkout. */
  @Setter
  @Column(name = "coupon_code", length = 30)
  private String couponCode;

  /**
   * Creates an empty cart.
   *
   * @param user owner
   */
  public Cart(User user) {
    this.user = user;
  }

  /**
   * Returns the items in insertion order.
   *
   * @return an unmodifiable view of the items
   */
  public List<CartItem> getItems() {
    return Collections.unmodifiableList(items);
  }

  /**
   * Finds the line of a product.
   *
   * @param productId product id
   * @return the line, if present
   */
  public Optional<CartItem> findItem(Long productId) {
    return items.stream().filter(i -> i.getProduct().getId().equals(productId)).findFirst();
  }

  /**
   * Adds a line for a product that is not in the cart yet.
   *
   * @param product the product
   * @param quantity quantity
   * @return the new line
   */
  public CartItem addItem(Product product, int quantity) {
    CartItem item = new CartItem(this, product, quantity);
    items.add(item);
    return item;
  }

  /**
   * Removes the line of a product.
   *
   * @param productId product id
   * @return {@code true} if a line was removed
   */
  public boolean removeItem(Long productId) {
    return items.removeIf(i -> i.getProduct().getId().equals(productId));
  }

  /** Removes all lines and the coupon. */
  public void clear() {
    items.clear();
    couponCode = null;
  }

  /**
   * Tells whether the cart has no lines.
   *
   * @return {@code true} if empty
   */
  public boolean isEmpty() {
    return items.isEmpty();
  }
}

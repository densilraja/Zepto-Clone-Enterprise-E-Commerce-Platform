package com.zepto.cart.repository;

import com.zepto.cart.entity.Cart;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for {@link Cart}. */
public interface CartRepository extends JpaRepository<Cart, Long> {

  /**
   * Finds a user's cart with its items and products.
   *
   * @param userId owner
   * @return the cart, if the user has one
   */
  @EntityGraph(attributePaths = {"items", "items.product", "items.product.category"})
  Optional<Cart> findByUserId(Long userId);
}

package com.zepto.product.service;

import com.zepto.common.web.PageResponse;
import com.zepto.product.dto.ProductRequest;
import com.zepto.product.dto.ProductResponse;
import com.zepto.product.dto.ProductSearchCriteria;
import com.zepto.product.entity.Product;
import com.zepto.security.AuthenticatedUser;
import org.springframework.data.domain.Pageable;

/**
 * Product catalogue. Shopper methods only see purchasable products; management methods enforce
 * ownership: a vendor manages only their own products, an administrator manages all.
 */
public interface ProductService {

  /**
   * Searches purchasable products.
   *
   * @param criteria filters
   * @param pageable page request
   * @return one page of products with availability
   */
  PageResponse<ProductResponse> search(ProductSearchCriteria criteria, Pageable pageable);

  /**
   * Returns a purchasable product.
   *
   * @param productId product id
   * @return the product
   * @throws com.zepto.common.exception.ResourceNotFoundException if missing, inactive or deleted
   */
  ProductResponse getVisible(Long productId);

  /**
   * Searches the products the actor may manage, including inactive ones.
   *
   * @param actor current vendor or administrator
   * @param criteria filters; the vendor filter is forced for vendors
   * @param pageable page request
   * @return one page of products
   */
  PageResponse<ProductResponse> searchManaged(
      AuthenticatedUser actor, ProductSearchCriteria criteria, Pageable pageable);

  /**
   * Returns a product the actor may manage.
   *
   * @param actor current vendor or administrator
   * @param productId product id
   * @return the product
   */
  ProductResponse getManaged(AuthenticatedUser actor, Long productId);

  /**
   * Creates a product with an empty inventory record. A vendor's product belongs to that vendor; an
   * administrator's product belongs to the platform.
   *
   * @param actor current vendor or administrator
   * @param request product data
   * @return the created product
   * @throws com.zepto.common.exception.ResourceAlreadyExistsException if the owner already lists a
   *     product with this name
   */
  ProductResponse create(AuthenticatedUser actor, ProductRequest request);

  /**
   * Updates a product the actor may manage.
   *
   * @param actor current vendor or administrator
   * @param productId product id
   * @param request new data
   * @return the updated product
   */
  ProductResponse update(AuthenticatedUser actor, Long productId, ProductRequest request);

  /**
   * Soft-deletes a product the actor may manage; it disappears from listings and carts reject it.
   *
   * @param actor current vendor or administrator
   * @param productId product id
   */
  void delete(AuthenticatedUser actor, Long productId);

  /**
   * Loads a product the actor may manage, for other modules (inventory, images).
   *
   * @param actor current vendor or administrator
   * @param productId product id
   * @return the product entity
   * @throws com.zepto.common.exception.ResourceNotFoundException if missing or owned by another
   *     vendor
   */
  Product requireManageable(AuthenticatedUser actor, Long productId);

  /**
   * Loads a product a shopper can buy, for the cart.
   *
   * @param productId product id
   * @return the product entity
   * @throws com.zepto.common.exception.BusinessException with {@code PRODUCT_UNAVAILABLE} if it is
   *     inactive or deleted
   */
  Product requirePurchasable(Long productId);
}

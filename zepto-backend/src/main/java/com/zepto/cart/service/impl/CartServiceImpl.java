package com.zepto.cart.service.impl;

import com.zepto.cart.dto.CartItemRequest;
import com.zepto.cart.dto.CartItemResponse;
import com.zepto.cart.dto.CartResponse;
import com.zepto.cart.entity.Cart;
import com.zepto.cart.entity.CartItem;
import com.zepto.cart.repository.CartRepository;
import com.zepto.cart.service.CartService;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.CouponNotApplicableException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InsufficientStockException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.money.MoneyUtils;
import com.zepto.coupon.dto.AppliedCoupon;
import com.zepto.coupon.service.CouponService;
import com.zepto.inventory.repository.InventoryRepository;
import com.zepto.product.entity.Product;
import com.zepto.product.service.ProductService;
import com.zepto.productimage.entity.ProductImage;
import com.zepto.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link CartService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

  /** Largest quantity of one product in a cart. */
  static final int MAX_QUANTITY_PER_ITEM = 50;

  private final CartRepository cartRepository;
  private final UserRepository userRepository;
  private final ProductService productService;
  private final InventoryRepository inventoryRepository;
  private final CouponService couponService;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public CartResponse getCart(Long userId) {
    return cartRepository
        .findByUserId(userId)
        .map(c -> toResponse(c, userId))
        .orElseGet(CartServiceImpl::emptyCart);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public CartResponse addItem(Long userId, CartItemRequest request) {
    Product product = productService.requirePurchasable(request.productId());
    Cart cart = cartRepository.findByUserId(userId).orElseGet(() -> createCart(userId));
    CartItem existing = cart.findItem(product.getId()).orElse(null);
    int newQuantity = request.quantity() + (existing == null ? 0 : existing.getQuantity());
    ensureQuantityAllowed(product, newQuantity);
    if (existing == null) {
      cart.addItem(product, newQuantity);
    } else {
      existing.setQuantity(newQuantity);
    }
    return toResponse(cart, userId);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public CartResponse updateQuantity(Long userId, Long productId, int quantity) {
    Cart cart = requireCart(userId);
    CartItem item =
        cart.findItem(productId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException("Product " + productId + " is not in the cart"));
    ensureQuantityAllowed(productService.requirePurchasable(productId), quantity);
    item.setQuantity(quantity);
    return toResponse(cart, userId);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public CartResponse removeItem(Long userId, Long productId) {
    Cart cart = requireCart(userId);
    if (!cart.removeItem(productId)) {
      throw new ResourceNotFoundException("Product " + productId + " is not in the cart");
    }
    return toResponse(cart, userId);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void clear(Long userId) {
    cartRepository.findByUserId(userId).ifPresent(Cart::clear);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public CartResponse applyCoupon(Long userId, String code) {
    Cart cart = requireNonEmptyCart(userId);
    AppliedCoupon applied = couponService.evaluate(code, userId, subtotal(cart));
    cart.setCouponCode(applied.code());
    return toResponse(cart, userId);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public CartResponse removeCoupon(Long userId) {
    Cart cart = requireCart(userId);
    cart.setCouponCode(null);
    return toResponse(cart, userId);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Cart requireNonEmptyCart(Long userId) {
    Cart cart = cartRepository.findByUserId(userId).orElse(null);
    if (cart == null || cart.isEmpty()) {
      throw new BusinessException(ErrorCode.CART_EMPTY, "Your cart is empty");
    }
    return cart;
  }

  /**
   * Checks a requested quantity against the per-item limit and available stock.
   *
   * @param product the product
   * @param quantity requested quantity
   */
  private void ensureQuantityAllowed(Product product, int quantity) {
    if (quantity > MAX_QUANTITY_PER_ITEM) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION,
          "You can buy at most " + MAX_QUANTITY_PER_ITEM + " units of one product");
    }
    int available =
        inventoryRepository.findAvailability(List.of(product.getId())).stream()
            .findFirst()
            .map(InventoryRepository.Availability::available)
            .orElse(0);
    if (quantity > available) {
      throw new InsufficientStockException(product.getName(), quantity, available);
    }
  }

  /**
   * Loads the user's cart or fails with 404.
   *
   * @param userId current user
   * @return the cart
   */
  private Cart requireCart(Long userId) {
    return cartRepository
        .findByUserId(userId)
        .orElseThrow(() -> new ResourceNotFoundException("You do not have a cart yet"));
  }

  /**
   * Creates and saves an empty cart.
   *
   * @param userId current user
   * @return the new cart
   */
  private Cart createCart(Long userId) {
    log.debug("Creating cart for user {}", userId);
    return cartRepository.save(new Cart(userRepository.getReferenceById(userId)));
  }

  /**
   * Prices the cart; an applied coupon that is no longer eligible gives no discount and a message
   * instead of an error.
   *
   * @param cart the cart
   * @param userId current user
   * @return the response
   */
  private CartResponse toResponse(Cart cart, Long userId) {
    List<CartItemResponse> items = cart.getItems().stream().map(CartServiceImpl::toItem).toList();
    BigDecimal subtotal = subtotal(cart);
    BigDecimal discount = MoneyUtils.ZERO;
    String couponMessage = null;
    if (cart.getCouponCode() != null && !cart.isEmpty()) {
      try {
        discount = couponService.evaluate(cart.getCouponCode(), userId, subtotal).discount();
      } catch (CouponNotApplicableException ex) {
        couponMessage = ex.getMessage();
      }
    }
    int totalItems = cart.getItems().stream().mapToInt(CartItem::getQuantity).sum();
    return new CartResponse(
        items,
        totalItems,
        subtotal,
        cart.getCouponCode(),
        couponMessage,
        discount,
        MoneyUtils.normalize(subtotal.subtract(discount)));
  }

  /**
   * Sums the line totals at current prices.
   *
   * @param cart the cart
   * @return the subtotal
   */
  static BigDecimal subtotal(Cart cart) {
    return cart.getItems().stream()
        .map(i -> i.getProduct().getEffectivePrice().multiply(BigDecimal.valueOf(i.getQuantity())))
        .reduce(MoneyUtils.ZERO, BigDecimal::add)
        .setScale(MoneyUtils.SCALE, MoneyUtils.ROUNDING);
  }

  /**
   * Converts a line.
   *
   * @param item the line
   * @return the response
   */
  private static CartItemResponse toItem(CartItem item) {
    Product product = item.getProduct();
    BigDecimal unitPrice = MoneyUtils.normalize(product.getEffectivePrice());
    String imageUrl =
        product.getImages().stream().findFirst().map(ProductImage::getUrl).orElse(null);
    return new CartItemResponse(
        product.getId(),
        product.getName(),
        imageUrl,
        product.getUnit(),
        unitPrice,
        item.getQuantity(),
        MoneyUtils.normalize(unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()))),
        product.isPurchasable());
  }

  /**
   * Returns an empty cart response.
   *
   * @return the empty cart
   */
  private static CartResponse emptyCart() {
    return new CartResponse(
        List.of(), 0, MoneyUtils.ZERO, null, null, MoneyUtils.ZERO, MoneyUtils.ZERO);
  }
}

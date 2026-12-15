package com.zepto.cart.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.zepto.cart.dto.CartItemRequest;
import com.zepto.cart.dto.CartResponse;
import com.zepto.cart.entity.Cart;
import com.zepto.cart.repository.CartRepository;
import com.zepto.category.entity.Category;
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
import com.zepto.support.Entities;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link CartServiceImpl}. */
@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

  private static final Long USER_ID = 7L;

  @Mock private CartRepository cartRepository;
  @Mock private UserRepository userRepository;
  @Mock private ProductService productService;
  @Mock private InventoryRepository inventoryRepository;
  @Mock private CouponService couponService;

  private CartServiceImpl service;

  @BeforeEach
  void setUp() {
    service =
        new CartServiceImpl(
            cartRepository, userRepository, productService, inventoryRepository, couponService);
  }

  @Test
  @DisplayName("getCart returns an empty response when user has no cart")
  void getCart_noCartYet_returnsEmptyCartResponse() {
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

    CartResponse response = service.getCart(USER_ID);

    assertThat(response.items()).isEmpty();
    assertThat(response.totalItems()).isZero();
    assertThat(response.subtotal()).isEqualByComparingTo(MoneyUtils.ZERO);
    assertThat(response.discount()).isEqualByComparingTo(MoneyUtils.ZERO);
    assertThat(response.total()).isEqualByComparingTo(MoneyUtils.ZERO);
    assertThat(response.couponCode()).isNull();
    assertThat(response.couponMessage()).isNull();
  }

  @Test
  @DisplayName("getCart prices items using effective price and applies valid coupon")
  void getCart_withItemsAndValidCoupon_appliesDiscount() {
    Product milk = product(10L, "Milk", new BigDecimal("60.00"), new BigDecimal("50.00"));
    Product bread = product(11L, "Bread", new BigDecimal("40.00"), null);
    Cart cart = cartWithItems(milk, 2);
    cart.addItem(bread, 1);
    cart.setCouponCode("SAVE20");
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
    when(couponService.evaluate("SAVE20", USER_ID, new BigDecimal("140.00")))
        .thenReturn(new AppliedCoupon("SAVE20", new BigDecimal("20.00")));

    CartResponse response = service.getCart(USER_ID);

    assertThat(response.totalItems()).isEqualTo(3);
    assertThat(response.subtotal()).isEqualByComparingTo("140.00");
    assertThat(response.discount()).isEqualByComparingTo("20.00");
    assertThat(response.total()).isEqualByComparingTo("120.00");
    assertThat(response.couponCode()).isEqualTo("SAVE20");
    assertThat(response.couponMessage()).isNull();
  }

  @Test
  @DisplayName("getCart keeps coupon code with zero discount and message when coupon is ineligible")
  void getCart_appliedCouponNoLongerEligible_returnsZeroDiscountWithMessage() {
    Product milk = product(10L, "Milk", new BigDecimal("50.00"), null);
    Cart cart = cartWithItems(milk, 1);
    cart.setCouponCode("BIGORDER");
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
    when(couponService.evaluate("BIGORDER", USER_ID, new BigDecimal("50.00")))
        .thenThrow(new CouponNotApplicableException("Minimum order is 200"));

    CartResponse response = service.getCart(USER_ID);

    assertThat(response.discount()).isEqualByComparingTo(MoneyUtils.ZERO);
    assertThat(response.total()).isEqualByComparingTo("50.00");
    assertThat(response.couponCode()).isEqualTo("BIGORDER");
    assertThat(response.couponMessage()).isEqualTo("Minimum order is 200");
  }

  @Test
  @DisplayName("addItem creates a new cart when user has none and adds the item")
  void addItem_newCartAndNewProduct_createsCartAndAddsItem() {
    User user = customer();
    Product milk = product(10L, "Milk", new BigDecimal("60.00"), null);
    when(productService.requirePurchasable(10L)).thenReturn(milk);
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
    when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
    when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));
    when(inventoryRepository.findAvailability(List.of(10L)))
        .thenReturn(List.of(new InventoryRepository.Availability(10L, 10)));

    CartResponse response = service.addItem(USER_ID, new CartItemRequest(10L, 2));

    assertThat(response.items()).hasSize(1);
    assertThat(response.totalItems()).isEqualTo(2);
    assertThat(response.subtotal()).isEqualByComparingTo("120.00");
    verify(cartRepository).save(any(Cart.class));
  }

  @Test
  @DisplayName("addItem increments quantity when product is already in the cart")
  void addItem_existingProductInCart_incrementsQuantity() {
    Product milk = product(10L, "Milk", new BigDecimal("60.00"), null);
    Cart cart = cartWithItems(milk, 2);
    when(productService.requirePurchasable(10L)).thenReturn(milk);
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
    when(inventoryRepository.findAvailability(List.of(10L)))
        .thenReturn(List.of(new InventoryRepository.Availability(10L, 10)));

    CartResponse response = service.addItem(USER_ID, new CartItemRequest(10L, 3));

    assertThat(response.items()).hasSize(1);
    assertThat(response.totalItems()).isEqualTo(5);
    assertThat(response.subtotal()).isEqualByComparingTo("300.00");
  }

  @Test
  @DisplayName("addItem rejects combined quantity exceeding the per-item maximum")
  void addItem_exceedsMaxQuantityPerItem_throwsBusinessException() {
    Product milk = product(10L, "Milk", new BigDecimal("60.00"), null);
    Cart cart = cartWithItems(milk, 48);
    when(productService.requirePurchasable(10L)).thenReturn(milk);
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

    assertThatThrownBy(() -> service.addItem(USER_ID, new CartItemRequest(10L, 5)))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
    verifyNoInteractions(inventoryRepository);
  }

  @Test
  @DisplayName("addItem throws InsufficientStockException when requested exceeds available stock")
  void addItem_insufficientStock_throwsInsufficientStockException() {
    Product milk = product(10L, "Milk", new BigDecimal("60.00"), null);
    Cart cart = cartWithItems(milk, 2);
    when(productService.requirePurchasable(10L)).thenReturn(milk);
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
    when(inventoryRepository.findAvailability(List.of(10L)))
        .thenReturn(List.of(new InventoryRepository.Availability(10L, 3)));

    assertThatThrownBy(() -> service.addItem(USER_ID, new CartItemRequest(10L, 3)))
        .isInstanceOf(InsufficientStockException.class)
        .hasMessageContaining("Milk");
  }

  @Test
  @DisplayName("addItem treats missing inventory record as zero stock and throws")
  void addItem_noInventoryRecord_treatedAsZeroStockAndThrows() {
    Product milk = product(10L, "Milk", new BigDecimal("60.00"), null);
    Cart cart = new Cart(customer());
    when(productService.requirePurchasable(10L)).thenReturn(milk);
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
    when(inventoryRepository.findAvailability(List.of(10L))).thenReturn(List.of());

    assertThatThrownBy(() -> service.addItem(USER_ID, new CartItemRequest(10L, 1)))
        .isInstanceOf(InsufficientStockException.class);
  }

  @Test
  @DisplayName("updateQuantity sets new quantity when item is in cart and stock suffices")
  void updateQuantity_validItemAndStock_updatesQuantity() {
    Product milk = product(10L, "Milk", new BigDecimal("50.00"), null);
    Cart cart = cartWithItems(milk, 2);
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
    when(productService.requirePurchasable(10L)).thenReturn(milk);
    when(inventoryRepository.findAvailability(List.of(10L)))
        .thenReturn(List.of(new InventoryRepository.Availability(10L, 10)));

    CartResponse response = service.updateQuantity(USER_ID, 10L, 4);

    assertThat(response.totalItems()).isEqualTo(4);
    assertThat(response.subtotal()).isEqualByComparingTo("200.00");
  }

  @Test
  @DisplayName("updateQuantity throws ResourceNotFoundException when user has no cart")
  void updateQuantity_noCart_throwsResourceNotFound() {
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.updateQuantity(USER_ID, 10L, 2))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("updateQuantity throws ResourceNotFoundException when product is not in cart")
  void updateQuantity_productNotInCart_throwsResourceNotFound() {
    Cart cart = new Cart(customer());
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

    assertThatThrownBy(() -> service.updateQuantity(USER_ID, 99L, 2))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining("99");
  }

  @Test
  @DisplayName("removeItem deletes an existing product from the cart")
  void removeItem_existingItem_removesAndReturnsUpdatedCart() {
    Product milk = product(10L, "Milk", new BigDecimal("50.00"), null);
    Cart cart = cartWithItems(milk, 2);
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

    CartResponse response = service.removeItem(USER_ID, 10L);

    assertThat(response.items()).isEmpty();
    assertThat(response.totalItems()).isZero();
  }

  @Test
  @DisplayName("removeItem throws ResourceNotFoundException when product is not in cart")
  void removeItem_productNotInCart_throwsResourceNotFound() {
    Cart cart = new Cart(customer());
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

    assertThatThrownBy(() -> service.removeItem(USER_ID, 99L))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("clear removes all items and coupon from an existing cart")
  void clear_existingCart_clearsItemsAndCoupon() {
    Product milk = product(10L, "Milk", new BigDecimal("50.00"), null);
    Cart cart = cartWithItems(milk, 2);
    cart.setCouponCode("WELCOME10");
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

    service.clear(USER_ID);

    assertThat(cart.isEmpty()).isTrue();
    assertThat(cart.getCouponCode()).isNull();
  }

  @Test
  @DisplayName("applyCoupon stores normalized coupon code and returns discounted totals")
  void applyCoupon_validCoupon_setsCouponCodeAndReturnsDiscount() {
    Product milk = product(10L, "Milk", new BigDecimal("100.00"), null);
    Cart cart = cartWithItems(milk, 2);
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
    when(couponService.evaluate("save50", USER_ID, new BigDecimal("200.00")))
        .thenReturn(new AppliedCoupon("SAVE50", new BigDecimal("50.00")));
    when(couponService.evaluate("SAVE50", USER_ID, new BigDecimal("200.00")))
        .thenReturn(new AppliedCoupon("SAVE50", new BigDecimal("50.00")));

    CartResponse response = service.applyCoupon(USER_ID, "save50");

    assertThat(cart.getCouponCode()).isEqualTo("SAVE50");
    assertThat(response.discount()).isEqualByComparingTo("50.00");
    assertThat(response.total()).isEqualByComparingTo("150.00");
  }

  @Test
  @DisplayName("applyCoupon fails with CART_EMPTY when cart has no items")
  void applyCoupon_emptyCart_throwsCartEmpty() {
    Cart cart = new Cart(customer());
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

    assertThatThrownBy(() -> service.applyCoupon(USER_ID, "SAVE50"))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.CART_EMPTY);
    verifyNoInteractions(couponService);
  }

  @Test
  @DisplayName("applyCoupon propagates CouponNotApplicableException and leaves coupon unset")
  void applyCoupon_invalidCoupon_throwsCouponNotApplicable() {
    Product milk = product(10L, "Milk", new BigDecimal("100.00"), null);
    Cart cart = cartWithItems(milk, 1);
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
    when(couponService.evaluate("BADCODE", USER_ID, new BigDecimal("100.00")))
        .thenThrow(new CouponNotApplicableException("Unknown coupon"));

    assertThatThrownBy(() -> service.applyCoupon(USER_ID, "BADCODE"))
        .isInstanceOf(CouponNotApplicableException.class)
        .hasMessage("Unknown coupon");
    assertThat(cart.getCouponCode()).isNull();
  }

  @Test
  @DisplayName("removeCoupon clears coupon code and returns undiscounted total")
  void removeCoupon_existingCart_clearsCouponCode() {
    Product milk = product(10L, "Milk", new BigDecimal("100.00"), null);
    Cart cart = cartWithItems(milk, 1);
    cart.setCouponCode("SAVE20");
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

    CartResponse response = service.removeCoupon(USER_ID);

    assertThat(cart.getCouponCode()).isNull();
    assertThat(response.couponCode()).isNull();
    assertThat(response.discount()).isEqualByComparingTo(MoneyUtils.ZERO);
    assertThat(response.total()).isEqualByComparingTo("100.00");
  }

  @Test
  @DisplayName("requireNonEmptyCart throws CART_EMPTY when cart does not exist")
  void requireNonEmptyCart_missingCart_throwsCartEmpty() {
    when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.requireNonEmptyCart(USER_ID))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.CART_EMPTY);
  }

  private static User customer() {
    return Entities.withId(
        User.builder()
            .firstName("Asha")
            .lastName("Rao")
            .email("asha@zepto.com")
            .passwordHash("hash")
            .phone("9876543210")
            .role(UserRole.USER)
            .build(),
        USER_ID);
  }

  private static Product product(Long id, String name, BigDecimal price, BigDecimal discountPrice) {
    Category category =
        Entities.withId(
            Category.builder()
                .name("Essentials")
                .imageUrl("https://cdn.zepto.com/essentials.png")
                .build(),
            1L);
    return Entities.withId(
        Product.builder()
            .name(name)
            .price(price)
            .discountPrice(discountPrice)
            .unit("500 g")
            .category(category)
            .build(),
        id);
  }

  private static Cart cartWithItems(Product product, int quantity) {
    Cart cart = Entities.withId(new Cart(customer()), 100L);
    cart.addItem(product, quantity);
    return cart;
  }
}

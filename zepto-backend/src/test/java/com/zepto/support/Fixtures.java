package com.zepto.support;

import com.zepto.address.dto.AddressResponse;
import com.zepto.address.entity.AddressType;
import com.zepto.auth.dto.AuthResponse;
import com.zepto.cart.dto.CartResponse;
import com.zepto.category.dto.CategoryResponse;
import com.zepto.common.web.PageResponse;
import com.zepto.coupon.dto.CouponResponse;
import com.zepto.coupon.entity.DiscountType;
import com.zepto.delivery.dto.DeliveryPartnerResponse;
import com.zepto.delivery.dto.DeliveryResponse;
import com.zepto.delivery.entity.DeliveryStatus;
import com.zepto.inventory.dto.InventoryResponse;
import com.zepto.inventory.entity.InventoryStatus;
import com.zepto.order.dto.OrderResponse;
import com.zepto.order.entity.OrderStatus;
import com.zepto.payment.dto.PaymentResponse;
import com.zepto.payment.entity.PaymentStatus;
import com.zepto.product.dto.ProductImageResponse;
import com.zepto.product.dto.ProductResponse;
import com.zepto.user.dto.UserResponse;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.VendorStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Ready-made response records for controller tests. */
public final class Fixtures {

  /** A fixed instant. */
  public static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

  private Fixtures() {}

  /**
   * Wraps items in a one-page response.
   *
   * @param items page content
   * @param <T> item type
   * @return the page
   */
  public static <T> PageResponse<T> page(List<T> items) {
    return new PageResponse<>(items, 0, 20, items.size(), 1, true, true);
  }

  /**
   * @return a user
   */
  public static UserResponse user() {
    return new UserResponse(
        1L, "Asha", "Rao", "asha@example.com", "9876543210", UserRole.USER, true, NOW);
  }

  /**
   * @return a login response
   */
  public static AuthResponse auth() {
    return new AuthResponse("access.jwt", "Bearer", 900, user());
  }

  /**
   * @return an address
   */
  public static AddressResponse address() {
    return new AddressResponse(
        3L,
        "Asha",
        "9876543210",
        "1",
        "Main",
        null,
        "Pune",
        "MH",
        "411001",
        AddressType.HOME,
        true,
        null,
        null);
  }

  /**
   * @return an empty cart
   */
  public static CartResponse cart() {
    return new CartResponse(
        List.of(), 0, BigDecimal.ZERO, null, null, BigDecimal.ZERO, BigDecimal.ZERO);
  }

  /**
   * @return a category
   */
  public static CategoryResponse category() {
    return new CategoryResponse(4L, "Fruits", null, "https://img/x.jpg", true, NOW, NOW);
  }

  /**
   * @return a coupon
   */
  public static CouponResponse coupon() {
    return new CouponResponse(
        5L,
        "SAVE10",
        null,
        DiscountType.FIXED,
        BigDecimal.TEN,
        BigDecimal.ONE,
        null,
        NOW,
        true,
        1,
        null,
        0);
  }

  /**
   * @return a partner
   */
  public static DeliveryPartnerResponse partner() {
    return new DeliveryPartnerResponse(6L, 1L, "Ravi", "9123456780", "KA01AB1234", true);
  }

  /**
   * @return a delivery
   */
  public static DeliveryResponse delivery() {
    return new DeliveryResponse(
        8L,
        9L,
        "ZPT-1",
        "1 Main",
        "Ravi",
        "9123456780",
        DeliveryStatus.ASSIGNED,
        NOW,
        null,
        null,
        List.of());
  }

  /**
   * @return an inventory row
   */
  public static InventoryResponse inventory() {
    return new InventoryResponse(
        10L, 11L, "Milk", 5, 0, 5, 2, "MAIN", InventoryStatus.IN_STOCK, NOW);
  }

  /**
   * @return an order
   */
  public static OrderResponse order() {
    return new OrderResponse(
        9L,
        "ZPT-1",
        OrderStatus.PENDING_PAYMENT,
        List.of(),
        BigDecimal.TEN,
        BigDecimal.ZERO,
        BigDecimal.TEN,
        null,
        "Asha",
        "1 Main",
        "9876543210",
        null,
        null,
        NOW,
        NOW,
        null,
        null,
        null);
  }

  /**
   * @return a payment
   */
  public static PaymentResponse payment() {
    return new PaymentResponse(
        12L,
        9L,
        "ZPT-1",
        "order_1",
        null,
        "rzp_test",
        BigDecimal.TEN,
        "INR",
        PaymentStatus.CREATED,
        null,
        null,
        null);
  }

  /**
   * @return a product
   */
  public static ProductResponse product() {
    return new ProductResponse(
        11L,
        "Milk",
        null,
        BigDecimal.TEN,
        null,
        BigDecimal.TEN,
        null,
        "1 L",
        true,
        4L,
        "Dairy",
        null,
        null,
        List.of(),
        5,
        true,
        NOW,
        NOW);
  }

  /**
   * @return a product image
   */
  public static ProductImageResponse image() {
    return new ProductImageResponse(13L, "http://cdn/x.png", 0);
  }

  /**
   * @return a vendor
   */
  public static VendorResponse vendor() {
    return new VendorResponse(
        14L,
        "Fresh Mart",
        "27AAPFU0939F1ZV",
        null,
        BusinessType.GROCERY,
        VendorStatus.PENDING,
        null,
        "Ravi Shah",
        "shop@example.com",
        "9822223333",
        null,
        NOW);
  }
}

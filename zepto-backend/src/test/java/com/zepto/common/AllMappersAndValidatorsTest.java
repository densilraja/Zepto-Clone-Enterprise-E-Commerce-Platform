package com.zepto.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.zepto.address.dto.AddressResponse;
import com.zepto.address.entity.Address;
import com.zepto.address.entity.AddressType;
import com.zepto.address.mapper.AddressMapper;
import com.zepto.category.dto.CategoryResponse;
import com.zepto.category.entity.Category;
import com.zepto.category.mapper.CategoryMapper;
import com.zepto.common.entity.BaseEntity;
import com.zepto.common.validation.ValidationPatterns;
import com.zepto.coupon.dto.CouponResponse;
import com.zepto.coupon.entity.Coupon;
import com.zepto.coupon.entity.DiscountType;
import com.zepto.coupon.mapper.CouponMapper;
import com.zepto.delivery.dto.DeliveryPartnerResponse;
import com.zepto.delivery.dto.DeliveryResponse;
import com.zepto.delivery.dto.TrackingEventResponse;
import com.zepto.delivery.entity.Delivery;
import com.zepto.delivery.entity.DeliveryPartner;
import com.zepto.delivery.entity.DeliveryStatus;
import com.zepto.delivery.entity.DeliveryTracking;
import com.zepto.delivery.mapper.DeliveryMapper;
import com.zepto.inventory.dto.InventoryResponse;
import com.zepto.inventory.entity.Inventory;
import com.zepto.inventory.entity.InventoryStatus;
import com.zepto.inventory.mapper.InventoryMapper;
import com.zepto.order.dto.OrderItemResponse;
import com.zepto.order.dto.OrderResponse;
import com.zepto.order.dto.OrderSummaryResponse;
import com.zepto.order.entity.Order;
import com.zepto.order.entity.OrderItem;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.mapper.OrderMapper;
import com.zepto.payment.dto.PaymentResponse;
import com.zepto.payment.entity.Payment;
import com.zepto.payment.entity.PaymentStatus;
import com.zepto.payment.mapper.PaymentMapper;
import com.zepto.product.dto.ProductImageResponse;
import com.zepto.product.dto.ProductResponse;
import com.zepto.product.entity.Product;
import com.zepto.product.mapper.ProductMapper;
import com.zepto.productimage.entity.ProductImage;
import com.zepto.support.Entities;
import com.zepto.user.dto.UserResponse;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.mapper.UserMapper;
import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.mapper.VendorMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

/** Unit tests for all MapStruct mappers and {@link ValidationPatterns}. */
class AllMappersAndValidatorsTest {

  private static final Instant NOW = Instant.parse("2026-01-15T10:30:00Z");
  private static final Instant LATER = Instant.parse("2026-01-15T11:00:00Z");

  private final AddressMapper addressMapper = Mappers.getMapper(AddressMapper.class);
  private final CategoryMapper categoryMapper = Mappers.getMapper(CategoryMapper.class);
  private final CouponMapper couponMapper = Mappers.getMapper(CouponMapper.class);
  private final DeliveryMapper deliveryMapper = Mappers.getMapper(DeliveryMapper.class);
  private final InventoryMapper inventoryMapper = Mappers.getMapper(InventoryMapper.class);
  private final OrderMapper orderMapper = Mappers.getMapper(OrderMapper.class);
  private final PaymentMapper paymentMapper = Mappers.getMapper(PaymentMapper.class);
  private final ProductMapper productMapper = Mappers.getMapper(ProductMapper.class);
  private final UserMapper userMapper = Mappers.getMapper(UserMapper.class);
  private final VendorMapper vendorMapper = Mappers.getMapper(VendorMapper.class);

  private static User sampleUser(long id, UserRole role) {
    User user =
        User.builder()
            .firstName("Asha")
            .lastName("Rao")
            .email("asha@example.com")
            .passwordHash("$2a$10$hash")
            .phone("9876543210")
            .role(role)
            .build();
    Entities.withId(user, id);
    setAuditTimestamps(user, NOW, LATER);
    return user;
  }

  private static void setAuditTimestamps(BaseEntity entity, Instant created, Instant updated) {
    ReflectionTestUtils.setField(entity, BaseEntity.class, "createdAt", created, Instant.class);
    ReflectionTestUtils.setField(entity, BaseEntity.class, "updatedAt", updated, Instant.class);
  }

  @Test
  @DisplayName("AddressMapper maps full entity, edge fields, and null")
  void addressMapperMapsFullEdgeAndNull() {
    User owner = sampleUser(1L, UserRole.USER);
    Address full =
        Address.builder()
            .user(owner)
            .fullName("Asha Rao")
            .phoneNumber("9876543210")
            .houseNumber("42B")
            .street("MG Road")
            .landmark("Near Metro")
            .city("Pune")
            .state("Maharashtra")
            .pincode("411001")
            .addressType(AddressType.HOME)
            .latitude(new BigDecimal("18.5204303"))
            .longitude(new BigDecimal("73.8567437"))
            .build();
    full.setDefaultAddress(true);
    Entities.withId(full, 10L);

    AddressResponse response = addressMapper.toResponse(full);
    assertThat(response.id()).isEqualTo(10L);
    assertThat(response.fullName()).isEqualTo("Asha Rao");
    assertThat(response.phoneNumber()).isEqualTo("9876543210");
    assertThat(response.houseNumber()).isEqualTo("42B");
    assertThat(response.street()).isEqualTo("MG Road");
    assertThat(response.landmark()).isEqualTo("Near Metro");
    assertThat(response.city()).isEqualTo("Pune");
    assertThat(response.state()).isEqualTo("Maharashtra");
    assertThat(response.pincode()).isEqualTo("411001");
    assertThat(response.addressType()).isEqualTo(AddressType.HOME);
    assertThat(response.defaultAddress()).isTrue();
    assertThat(response.latitude()).isEqualByComparingTo("18.5204303");
    assertThat(response.longitude()).isEqualByComparingTo("73.8567437");

    Address minimal =
        Address.builder()
            .user(owner)
            .fullName("Asha")
            .phoneNumber("9876543210")
            .houseNumber("1")
            .street("Main")
            .city("Pune")
            .state("MH")
            .pincode("411001")
            .addressType(AddressType.OTHER)
            .build();
    AddressResponse minimalResp = addressMapper.toResponse(minimal);
    assertThat(minimalResp.id()).isNull();
    assertThat(minimalResp.landmark()).isNull();
    assertThat(minimalResp.latitude()).isNull();
    assertThat(minimalResp.longitude()).isNull();
    assertThat(minimalResp.defaultAddress()).isFalse();

    assertThat(addressMapper.toResponse(null)).isNull();
  }

  @Test
  @DisplayName("CategoryMapper maps full entity, edge fields, and null")
  void categoryMapperMapsFullEdgeAndNull() {
    Category full =
        Category.builder()
            .name("Fruits & Vegetables")
            .description("Fresh farm produce")
            .imageUrl("https://cdn.zepto.test/fruits.png")
            .build();
    Entities.withId(full, 4L);
    setAuditTimestamps(full, NOW, LATER);

    CategoryResponse response = categoryMapper.toResponse(full);
    assertThat(response.id()).isEqualTo(4L);
    assertThat(response.name()).isEqualTo("Fruits & Vegetables");
    assertThat(response.description()).isEqualTo("Fresh farm produce");
    assertThat(response.imageUrl()).isEqualTo("https://cdn.zepto.test/fruits.png");
    assertThat(response.active()).isTrue();
    assertThat(response.createdAt()).isEqualTo(NOW);
    assertThat(response.updatedAt()).isEqualTo(LATER);

    Category inactive =
        Category.builder().name("Hidden").description(null).imageUrl("https://cdn/x.png").build();
    inactive.setActive(false);
    CategoryResponse inactiveResp = categoryMapper.toResponse(inactive);
    assertThat(inactiveResp.description()).isNull();
    assertThat(inactiveResp.active()).isFalse();
    assertThat(inactiveResp.createdAt()).isNull();

    assertThat(categoryMapper.toResponse(null)).isNull();
  }

  @Test
  @DisplayName("CouponMapper maps full entity, edge fields, and null")
  void couponMapperMapsFullEdgeAndNull() {
    Coupon full =
        Coupon.builder()
            .code("SAVE20")
            .description("20% off")
            .discountType(DiscountType.PERCENTAGE)
            .discountValue(new BigDecimal("20.00"))
            .minimumOrderAmount(new BigDecimal("200.00"))
            .maximumDiscount(new BigDecimal("100.00"))
            .expiresAt(LATER)
            .perUserLimit(2)
            .totalUsageLimit(500)
            .build();
    full.incrementUsage();
    Entities.withId(full, 5L);

    CouponResponse response = couponMapper.toResponse(full);
    assertThat(response.id()).isEqualTo(5L);
    assertThat(response.code()).isEqualTo("SAVE20");
    assertThat(response.description()).isEqualTo("20% off");
    assertThat(response.discountType()).isEqualTo(DiscountType.PERCENTAGE);
    assertThat(response.discountValue()).isEqualByComparingTo("20.00");
    assertThat(response.minimumOrderAmount()).isEqualByComparingTo("200.00");
    assertThat(response.maximumDiscount()).isEqualByComparingTo("100.00");
    assertThat(response.expiresAt()).isEqualTo(LATER);
    assertThat(response.active()).isTrue();
    assertThat(response.perUserLimit()).isEqualTo(2);
    assertThat(response.totalUsageLimit()).isEqualTo(500);
    assertThat(response.timesUsed()).isEqualTo(1);

    Coupon unlimited =
        Coupon.builder()
            .code("FLAT50")
            .discountType(DiscountType.FIXED)
            .discountValue(new BigDecimal("50.00"))
            .minimumOrderAmount(BigDecimal.ZERO)
            .expiresAt(NOW)
            .perUserLimit(1)
            .build();
    unlimited.setActive(false);
    CouponResponse unlimitedResp = couponMapper.toResponse(unlimited);
    assertThat(unlimitedResp.description()).isNull();
    assertThat(unlimitedResp.maximumDiscount()).isNull();
    assertThat(unlimitedResp.totalUsageLimit()).isNull();
    assertThat(unlimitedResp.active()).isFalse();

    assertThat(couponMapper.toResponse(null)).isNull();
  }

  @Test
  @DisplayName("DeliveryMapper maps delivery, tracking event, partner, and null/edge cases")
  void deliveryMapperMapsFullEdgeAndNull() {
    User courierUser = sampleUser(20L, UserRole.DELIVERY_PARTNER);
    DeliveryPartner partner = new DeliveryPartner(courierUser, "MH12AB1234");
    Entities.withId(partner, 6L);

    Order order =
        Order.builder()
            .orderNumber("ZPT-2026-001")
            .user(sampleUser(1L, UserRole.USER))
            .recipientName("Asha Rao")
            .deliveryAddress("42B, MG Road, Pune - 411001")
            .contactNumber("9876543210")
            .paymentDueAt(LATER)
            .build();
    Entities.withId(order, 9L);

    Delivery delivery = new Delivery(order, partner, NOW);
    delivery.advance(DeliveryStatus.PICKED_UP, "Picked from dark store", NOW.plusSeconds(300));
    delivery.advance(DeliveryStatus.DELIVERED, "Left at door", LATER);
    Entities.withId(delivery, 8L);

    DeliveryResponse response = deliveryMapper.toResponse(delivery);
    assertThat(response.id()).isEqualTo(8L);
    assertThat(response.orderId()).isEqualTo(9L);
    assertThat(response.orderNumber()).isEqualTo("ZPT-2026-001");
    assertThat(response.deliveryAddress()).isEqualTo("42B, MG Road, Pune - 411001");
    assertThat(response.partnerName()).isEqualTo("Asha Rao");
    assertThat(response.partnerPhone()).isEqualTo("9876543210");
    assertThat(response.status()).isEqualTo(DeliveryStatus.DELIVERED);
    assertThat(response.assignedAt()).isEqualTo(NOW);
    assertThat(response.pickedUpAt()).isEqualTo(NOW.plusSeconds(300));
    assertThat(response.deliveredAt()).isEqualTo(LATER);
    assertThat(response.events()).hasSize(3);
    assertThat(response.events().get(2).status()).isEqualTo(DeliveryStatus.DELIVERED);
    assertThat(response.events().get(2).note()).isEqualTo("Left at door");

    DeliveryTracking tracking = delivery.getEvents().get(1);
    TrackingEventResponse eventResponse = deliveryMapper.toEvent(tracking);
    assertThat(eventResponse.status()).isEqualTo(DeliveryStatus.PICKED_UP);
    assertThat(eventResponse.note()).isEqualTo("Picked from dark store");
    assertThat(eventResponse.recordedAt()).isEqualTo(NOW.plusSeconds(300));

    DeliveryPartnerResponse partnerResp = deliveryMapper.toPartnerResponse(partner);
    assertThat(partnerResp.id()).isEqualTo(6L);
    assertThat(partnerResp.userId()).isEqualTo(20L);
    assertThat(partnerResp.name()).isEqualTo("Asha Rao");
    assertThat(partnerResp.phone()).isEqualTo("9876543210");
    assertThat(partnerResp.vehicleNumber()).isEqualTo("MH12AB1234");
    assertThat(partnerResp.available()).isTrue();

    // Null nested associations
    DeliveryPartner partnerWithoutUser = new DeliveryPartner(null, "KA01XY9999");
    DeliveryPartnerResponse noUserPartnerResp =
        deliveryMapper.toPartnerResponse(partnerWithoutUser);
    assertThat(noUserPartnerResp.userId()).isNull();
    assertThat(noUserPartnerResp.name()).isNull();
    assertThat(noUserPartnerResp.phone()).isNull();

    Delivery detachedDelivery = new Delivery(null, partnerWithoutUser, NOW);
    DeliveryResponse detachedResp = deliveryMapper.toResponse(detachedDelivery);
    assertThat(detachedResp.orderId()).isNull();
    assertThat(detachedResp.orderNumber()).isNull();
    assertThat(detachedResp.deliveryAddress()).isNull();
    assertThat(detachedResp.partnerName()).isNull();
    assertThat(detachedResp.partnerPhone()).isNull();

    Delivery nullPartnerDelivery = new Delivery(null, null, NOW);
    DeliveryResponse nullPartnerResp = deliveryMapper.toResponse(nullPartnerDelivery);
    assertThat(nullPartnerResp.partnerName()).isNull();
    assertThat(nullPartnerResp.partnerPhone()).isNull();

    assertThat(deliveryMapper.toResponse(null)).isNull();
    assertThat(deliveryMapper.toEvent(null)).isNull();
    assertThat(deliveryMapper.toPartnerResponse(null)).isNull();
  }

  @Test
  @DisplayName("InventoryMapper maps full entity, null product, and null")
  void inventoryMapperMapsFullEdgeAndNull() {
    Category category = Category.builder().name("Dairy").imageUrl("https://cdn/d.png").build();
    Product product =
        Product.builder()
            .name("Whole Milk")
            .price(new BigDecimal("60.00"))
            .category(category)
            .build();
    Entities.withId(product, 11L);

    Inventory inventory = new Inventory(product, 25, 5, "BLR-CENTRAL");
    inventory.reserve(4);
    Entities.withId(inventory, 10L);
    setAuditTimestamps(inventory, NOW, LATER);

    InventoryResponse response = inventoryMapper.toResponse(inventory);
    assertThat(response.id()).isEqualTo(10L);
    assertThat(response.productId()).isEqualTo(11L);
    assertThat(response.productName()).isEqualTo("Whole Milk");
    assertThat(response.totalQuantity()).isEqualTo(25);
    assertThat(response.reservedQuantity()).isEqualTo(4);
    assertThat(response.availableQuantity()).isEqualTo(21);
    assertThat(response.lowStockThreshold()).isEqualTo(5);
    assertThat(response.warehouse()).isEqualTo("BLR-CENTRAL");
    assertThat(response.status()).isEqualTo(InventoryStatus.IN_STOCK);
    assertThat(response.updatedAt()).isEqualTo(LATER);

    Inventory orphan = new Inventory(null, 0, 5, "WH-1");
    InventoryResponse orphanResp = inventoryMapper.toResponse(orphan);
    assertThat(orphanResp.productId()).isNull();
    assertThat(orphanResp.productName()).isNull();
    assertThat(orphanResp.status()).isEqualTo(InventoryStatus.OUT_OF_STOCK);

    assertThat(inventoryMapper.toResponse(null)).isNull();
  }

  @Test
  @DisplayName("OrderMapper maps full order, summary, order items, and null/edge cases")
  void orderMapperMapsFullEdgeAndNull() {
    Category category = Category.builder().name("Dairy").imageUrl("https://cdn/d.png").build();
    Product product =
        Product.builder().name("Butter").price(new BigDecimal("55.00")).category(category).build();
    Entities.withId(product, 11L);

    Order order =
        Order.builder()
            .orderNumber("ZPT-2026-009")
            .user(sampleUser(1L, UserRole.USER))
            .recipientName("Asha Rao")
            .deliveryAddress("42B, MG Road, Pune - 411001")
            .contactNumber("9876543210")
            .deliveryLatitude(new BigDecimal("18.5204303"))
            .deliveryLongitude(new BigDecimal("73.8567437"))
            .paymentDueAt(LATER)
            .build();
    OrderItem item =
        OrderItem.builder()
            .product(product)
            .productName("Butter")
            .vendorId(14L)
            .quantity(2)
            .price(new BigDecimal("55.00"))
            .build();
    order.addItem(item);
    order.setCouponCode("SAVE10");
    order.applyTotals(new BigDecimal("110.00"), new BigDecimal("10.00"));
    order.cancel("Changed mind", LATER);
    Entities.withId(order, 9L);
    setAuditTimestamps(order, NOW, LATER);

    OrderResponse response = orderMapper.toResponse(order);
    assertThat(response.id()).isEqualTo(9L);
    assertThat(response.orderNumber()).isEqualTo("ZPT-2026-009");
    assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
    assertThat(response.items()).hasSize(1);
    assertThat(response.items().get(0).productId()).isEqualTo(11L);
    assertThat(response.items().get(0).productName()).isEqualTo("Butter");
    assertThat(response.items().get(0).quantity()).isEqualTo(2);
    assertThat(response.items().get(0).price()).isEqualByComparingTo("55.00");
    assertThat(response.items().get(0).totalPrice()).isEqualByComparingTo("110.00");
    assertThat(response.subtotal()).isEqualByComparingTo("110.00");
    assertThat(response.discountAmount()).isEqualByComparingTo("10.00");
    assertThat(response.totalAmount()).isEqualByComparingTo("100.00");
    assertThat(response.couponCode()).isEqualTo("SAVE10");
    assertThat(response.recipientName()).isEqualTo("Asha Rao");
    assertThat(response.deliveryAddress()).isEqualTo("42B, MG Road, Pune - 411001");
    assertThat(response.contactNumber()).isEqualTo("9876543210");
    assertThat(response.deliveryLatitude()).isEqualByComparingTo("18.5204303");
    assertThat(response.deliveryLongitude()).isEqualByComparingTo("73.8567437");
    assertThat(response.paymentDueAt()).isEqualTo(LATER);
    assertThat(response.placedAt()).isEqualTo(NOW);
    assertThat(response.cancelledAt()).isEqualTo(LATER);
    assertThat(response.cancellationReason()).isEqualTo("Changed mind");

    OrderSummaryResponse summary = orderMapper.toSummary(order);
    assertThat(summary.id()).isEqualTo(9L);
    assertThat(summary.orderNumber()).isEqualTo("ZPT-2026-009");
    assertThat(summary.status()).isEqualTo(OrderStatus.CANCELLED);
    assertThat(summary.totalAmount()).isEqualByComparingTo("100.00");
    assertThat(summary.placedAt()).isEqualTo(NOW);

    OrderItem itemWithoutProduct =
        OrderItem.builder()
            .product(null)
            .productName("Deleted SKU")
            .quantity(1)
            .price(BigDecimal.TEN)
            .build();
    OrderItemResponse orphanItem = orderMapper.toItemResponse(itemWithoutProduct);
    assertThat(orphanItem.productId()).isNull();
    assertThat(orphanItem.productName()).isEqualTo("Deleted SKU");

    assertThat(orderMapper.toResponse(null)).isNull();
    assertThat(orderMapper.toSummary(null)).isNull();
    assertThat(orderMapper.toItemResponse(null)).isNull();
  }

  @Test
  @DisplayName("PaymentMapper maps full payment, null order, null payment, and both null")
  void paymentMapperMapsFullEdgeAndNull() {
    Order order =
        Order.builder()
            .orderNumber("ZPT-2026-012")
            .user(sampleUser(1L, UserRole.USER))
            .recipientName("Asha")
            .deliveryAddress("Pune")
            .contactNumber("9876543210")
            .build();
    Entities.withId(order, 9L);

    Payment payment = new Payment(order, "order_rzp_1", new BigDecimal("249.50"), "INR");
    payment.markSucceeded("pay_rzp_1", "secret_sig", "upi", NOW);
    Entities.withId(payment, 12L);

    PaymentResponse response = paymentMapper.toResponse(payment, "rzp_test_key");
    assertThat(response.id()).isEqualTo(12L);
    assertThat(response.orderId()).isEqualTo(9L);
    assertThat(response.orderNumber()).isEqualTo("ZPT-2026-012");
    assertThat(response.razorpayOrderId()).isEqualTo("order_rzp_1");
    assertThat(response.razorpayPaymentId()).isEqualTo("pay_rzp_1");
    assertThat(response.razorpayKeyId()).isEqualTo("rzp_test_key");
    assertThat(response.amount()).isEqualByComparingTo("249.50");
    assertThat(response.currency()).isEqualTo("INR");
    assertThat(response.status()).isEqualTo(PaymentStatus.SUCCESS);
    assertThat(response.method()).isEqualTo("upi");
    assertThat(response.failureReason()).isNull();
    assertThat(response.paidAt()).isEqualTo(NOW);

    Payment failedNoOrder = new Payment(null, "order_rzp_2", BigDecimal.TEN, "INR");
    failedNoOrder.markFailed("Insufficient funds");
    PaymentResponse failedResp = paymentMapper.toResponse(failedNoOrder, "rzp_test_key");
    assertThat(failedResp.orderId()).isNull();
    assertThat(failedResp.orderNumber()).isNull();
    assertThat(failedResp.status()).isEqualTo(PaymentStatus.FAILED);
    assertThat(failedResp.failureReason()).isEqualTo("Insufficient funds");

    PaymentResponse keyOnly = paymentMapper.toResponse(null, "rzp_test_key");
    assertThat(keyOnly).isNotNull();
    assertThat(keyOnly.id()).isNull();
    assertThat(keyOnly.razorpayKeyId()).isEqualTo("rzp_test_key");

    assertThat(paymentMapper.toResponse(null, null)).isNull();
  }

  @Test
  @DisplayName("ProductMapper maps full product, platform product, images, and null")
  void productMapperMapsFullEdgeAndNull() {
    Category category = Category.builder().name("Dairy").imageUrl("https://cdn/d.png").build();
    Entities.withId(category, 4L);

    Vendor vendor =
        Vendor.builder()
            .shopName("Fresh Mart")
            .gstNumber("27AAPFU0939F1ZV")
            .businessType(BusinessType.GROCERY)
            .user(sampleUser(2L, UserRole.VENDOR))
            .build();
    Entities.withId(vendor, 14L);

    Product product =
        Product.builder()
            .name("Organic Milk")
            .description("A2 cow milk")
            .price(new BigDecimal("80.00"))
            .discountPrice(new BigDecimal("72.00"))
            .brand("FarmFresh")
            .unit("1 L")
            .category(category)
            .vendor(vendor)
            .build();
    Entities.withId(product, 11L);
    setAuditTimestamps(product, NOW, LATER);

    ProductImage img =
        ProductImage.builder()
            .product(product)
            .storageKey("products/11/a.png")
            .url("https://cdn.zepto.test/a.png")
            .contentType("image/png")
            .sizeBytes(2048L)
            .sortOrder(0)
            .build();
    Entities.withId(img, 13L);
    ReflectionTestUtils.setField(product, "images", List.of(img));

    ProductResponse response = productMapper.toResponse(product, 5);
    assertThat(response.id()).isEqualTo(11L);
    assertThat(response.name()).isEqualTo("Organic Milk");
    assertThat(response.description()).isEqualTo("A2 cow milk");
    assertThat(response.price()).isEqualByComparingTo("80.00");
    assertThat(response.discountPrice()).isEqualByComparingTo("72.00");
    assertThat(response.effectivePrice()).isEqualByComparingTo("72.00");
    assertThat(response.brand()).isEqualTo("FarmFresh");
    assertThat(response.unit()).isEqualTo("1 L");
    assertThat(response.active()).isTrue();
    assertThat(response.categoryId()).isEqualTo(4L);
    assertThat(response.categoryName()).isEqualTo("Dairy");
    assertThat(response.vendorId()).isEqualTo(14L);
    assertThat(response.vendorName()).isEqualTo("Fresh Mart");
    assertThat(response.images()).hasSize(1);
    assertThat(response.images().get(0).id()).isEqualTo(13L);
    assertThat(response.images().get(0).url()).isEqualTo("https://cdn.zepto.test/a.png");
    assertThat(response.images().get(0).sortOrder()).isZero();
    assertThat(response.availableQuantity()).isEqualTo(5);
    assertThat(response.inStock()).isTrue();
    assertThat(response.createdAt()).isEqualTo(NOW);
    assertThat(response.updatedAt()).isEqualTo(LATER);

    ProductImageResponse imageResp = productMapper.toImageResponse(img);
    assertThat(imageResp.id()).isEqualTo(13L);
    assertThat(imageResp.url()).isEqualTo("https://cdn.zepto.test/a.png");
    assertThat(imageResp.sortOrder()).isZero();

    // Platform product (null vendor, null category, null discount, out of stock)
    Product platformProduct =
        Product.builder().name("Zepto Bag").price(new BigDecimal("15.00")).build();
    ProductResponse platformResp = productMapper.toResponse(platformProduct, 0);
    assertThat(platformResp.categoryId()).isNull();
    assertThat(platformResp.categoryName()).isNull();
    assertThat(platformResp.vendorId()).isNull();
    assertThat(platformResp.vendorName()).isNull();
    assertThat(platformResp.effectivePrice()).isEqualByComparingTo("15.00");
    assertThat(platformResp.availableQuantity()).isZero();
    assertThat(platformResp.inStock()).isFalse();

    assertThat(productMapper.toResponse(null, 5)).isNull();
    assertThat(productMapper.toImageResponse(null)).isNull();
  }

  @Test
  @DisplayName("UserMapper maps full entity, disabled user, and null")
  void userMapperMapsFullEdgeAndNull() {
    User full = sampleUser(1L, UserRole.ADMIN);

    UserResponse response = userMapper.toResponse(full);
    assertThat(response.id()).isEqualTo(1L);
    assertThat(response.firstName()).isEqualTo("Asha");
    assertThat(response.lastName()).isEqualTo("Rao");
    assertThat(response.email()).isEqualTo("asha@example.com");
    assertThat(response.phone()).isEqualTo("9876543210");
    assertThat(response.role()).isEqualTo(UserRole.ADMIN);
    assertThat(response.enabled()).isTrue();
    assertThat(response.createdAt()).isEqualTo(NOW);

    User disabled = sampleUser(2L, UserRole.USER);
    disabled.setEnabled(false);
    assertThat(userMapper.toResponse(disabled).enabled()).isFalse();

    assertThat(userMapper.toResponse(null)).isNull();
  }

  @Test
  @DisplayName("VendorMapper maps full vendor, null user, and null")
  void vendorMapperMapsFullEdgeAndNull() {
    User owner = sampleUser(2L, UserRole.VENDOR);
    User admin = sampleUser(3L, UserRole.ADMIN);
    Vendor vendor =
        Vendor.builder()
            .shopName("Fresh Mart")
            .gstNumber("27AAPFU0939F1ZV")
            .panNumber("AAPFU0939F")
            .businessType(BusinessType.GROCERY)
            .user(owner)
            .build();
    vendor.changeStatus(VendorStatus.APPROVED, null, admin, LATER);
    Entities.withId(vendor, 14L);
    setAuditTimestamps(vendor, NOW, LATER);

    VendorResponse response = vendorMapper.toResponse(vendor);
    assertThat(response.id()).isEqualTo(14L);
    assertThat(response.shopName()).isEqualTo("Fresh Mart");
    assertThat(response.gstNumber()).isEqualTo("27AAPFU0939F1ZV");
    assertThat(response.panNumber()).isEqualTo("AAPFU0939F");
    assertThat(response.businessType()).isEqualTo(BusinessType.GROCERY);
    assertThat(response.status()).isEqualTo(VendorStatus.APPROVED);
    assertThat(response.rejectionReason()).isNull();
    assertThat(response.ownerName()).isEqualTo("Asha Rao");
    assertThat(response.email()).isEqualTo("asha@example.com");
    assertThat(response.phone()).isEqualTo("9876543210");
    assertThat(response.approvedAt()).isEqualTo(LATER);
    assertThat(response.createdAt()).isEqualTo(NOW);

    Vendor noOwner =
        Vendor.builder()
            .shopName("Orphan Shop")
            .gstNumber("29ABCDE1234F1Z5")
            .panNumber(null)
            .businessType(BusinessType.DAIRY)
            .user(null)
            .build();
    VendorResponse noOwnerResp = vendorMapper.toResponse(noOwner);
    assertThat(noOwnerResp.ownerName()).isNull();
    assertThat(noOwnerResp.email()).isNull();
    assertThat(noOwnerResp.phone()).isNull();
    assertThat(noOwnerResp.panNumber()).isNull();

    assertThat(vendorMapper.toResponse(null)).isNull();
  }

  @Test
  @DisplayName("ValidationPatterns PHONE matches valid Indian mobiles and rejects invalid values")
  void phonePatternValidation() {
    Pattern p = Pattern.compile(ValidationPatterns.PHONE);
    assertThat(ValidationPatterns.PHONE_MESSAGE).isNotBlank();

    assertThat(p.matcher("9876543210").matches()).isTrue();
    assertThat(p.matcher("6000000000").matches()).isTrue();
    assertThat(p.matcher("7123456789").matches()).isTrue();
    assertThat(p.matcher("8999999999").matches()).isTrue();

    assertThat(p.matcher("5876543210").matches()).isFalse();
    assertThat(p.matcher("0987654321").matches()).isFalse();
    assertThat(p.matcher("987654321").matches()).isFalse();
    assertThat(p.matcher("98765432101").matches()).isFalse();
    assertThat(p.matcher("98765abcde").matches()).isFalse();
    assertThat(p.matcher("").matches()).isFalse();
  }

  @Test
  @DisplayName("ValidationPatterns PINCODE matches valid 6-digit PINs and rejects invalid values")
  void pincodePatternValidation() {
    Pattern p = Pattern.compile(ValidationPatterns.PINCODE);
    assertThat(ValidationPatterns.PINCODE_MESSAGE).isNotBlank();

    assertThat(p.matcher("411001").matches()).isTrue();
    assertThat(p.matcher("110001").matches()).isTrue();
    assertThat(p.matcher("999999").matches()).isTrue();

    assertThat(p.matcher("011001").matches()).isFalse();
    assertThat(p.matcher("41100").matches()).isFalse();
    assertThat(p.matcher("4110012").matches()).isFalse();
    assertThat(p.matcher("41100A").matches()).isFalse();
    assertThat(p.matcher("").matches()).isFalse();
  }

  @Test
  @DisplayName("ValidationPatterns GSTIN matches valid GSTINs and rejects invalid values")
  void gstinPatternValidation() {
    Pattern p = Pattern.compile(ValidationPatterns.GSTIN);
    assertThat(ValidationPatterns.GSTIN_MESSAGE).isNotBlank();

    assertThat(p.matcher("27AAPFU0939F1ZV").matches()).isTrue();
    assertThat(p.matcher("29ABCDE1234F1Z5").matches()).isTrue();
    assertThat(p.matcher("07AAAAA0000AAZ0").matches()).isTrue();

    assertThat(p.matcher("27aapfu0939f1zv").matches()).isFalse();
    assertThat(p.matcher("27AAPFU0939F1XV").matches()).isFalse();
    assertThat(p.matcher("27AAPFU0939F0ZV").matches()).isFalse();
    assertThat(p.matcher("27AAPFU0939F1Z").matches()).isFalse();
    assertThat(p.matcher("A7AAPFU0939F1ZV").matches()).isFalse();
    assertThat(p.matcher("").matches()).isFalse();
  }

  @Test
  @DisplayName("ValidationPatterns PAN matches valid PANs and rejects invalid values")
  void panPatternValidation() {
    Pattern p = Pattern.compile(ValidationPatterns.PAN);
    assertThat(ValidationPatterns.PAN_MESSAGE).isNotBlank();

    assertThat(p.matcher("ABCDE1234F").matches()).isTrue();
    assertThat(p.matcher("AAPFU0939F").matches()).isTrue();

    assertThat(p.matcher("abcde1234f").matches()).isFalse();
    assertThat(p.matcher("ABCD12345F").matches()).isFalse();
    assertThat(p.matcher("ABCDE123F").matches()).isFalse();
    assertThat(p.matcher("ABCDE12345").matches()).isFalse();
    assertThat(p.matcher("").matches()).isFalse();
  }

  @Test
  @DisplayName("ValidationPatterns PASSWORD enforces complexity and BCrypt length bounds")
  void passwordPatternValidation() {
    Pattern p = Pattern.compile(ValidationPatterns.PASSWORD);
    assertThat(ValidationPatterns.PASSWORD_MESSAGE).isNotBlank();

    assertThat(p.matcher("Strong@1").matches()).isTrue();
    assertThat(p.matcher("Aa1!xxxx").matches()).isTrue();
    assertThat(p.matcher("A".repeat(69) + "a1!").matches()).isTrue();

    assertThat(p.matcher("Short@1").matches()).isFalse();
    assertThat(p.matcher("A".repeat(70) + "a1!").matches()).isFalse();
    assertThat(p.matcher("alllower1!").matches()).isFalse();
    assertThat(p.matcher("ALLUPPER1!").matches()).isFalse();
    assertThat(p.matcher("NoDigits@!").matches()).isFalse();
    assertThat(p.matcher("NoSymbol12").matches()).isFalse();
    assertThat(p.matcher("").matches()).isFalse();
  }

  @Test
  @DisplayName("ValidationPatterns COUPON_CODE matches valid codes and rejects invalid values")
  void couponCodePatternValidation() {
    Pattern p = Pattern.compile(ValidationPatterns.COUPON_CODE);
    assertThat(ValidationPatterns.COUPON_CODE_MESSAGE).isNotBlank();

    assertThat(p.matcher("SAVE10").matches()).isTrue();
    assertThat(p.matcher("ABC").matches()).isTrue();
    assertThat(p.matcher("ZEPTO_2026-OFF").matches()).isTrue();
    assertThat(p.matcher("A".repeat(30)).matches()).isTrue();

    assertThat(p.matcher("AB").matches()).isFalse();
    assertThat(p.matcher("A".repeat(31)).matches()).isFalse();
    assertThat(p.matcher("save10").matches()).isFalse();
    assertThat(p.matcher("SAVE 10").matches()).isFalse();
    assertThat(p.matcher("SAVE@10").matches()).isFalse();
    assertThat(p.matcher("").matches()).isFalse();
  }
}

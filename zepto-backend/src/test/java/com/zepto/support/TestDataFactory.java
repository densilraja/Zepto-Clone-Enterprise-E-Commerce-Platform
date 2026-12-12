package com.zepto.support;

import com.zepto.address.dto.AddressRequest;
import com.zepto.address.entity.AddressType;
import com.zepto.address.service.AddressService;
import com.zepto.cart.dto.CartItemRequest;
import com.zepto.cart.service.CartService;
import com.zepto.category.entity.Category;
import com.zepto.category.repository.CategoryRepository;
import com.zepto.coupon.entity.Coupon;
import com.zepto.coupon.entity.DiscountType;
import com.zepto.coupon.repository.CouponRepository;
import com.zepto.delivery.entity.DeliveryPartner;
import com.zepto.delivery.repository.DeliveryPartnerRepository;
import com.zepto.inventory.entity.Inventory;
import com.zepto.inventory.repository.InventoryRepository;
import com.zepto.order.dto.PlaceOrderRequest;
import com.zepto.order.entity.Order;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.service.OrderService;
import com.zepto.product.entity.Product;
import com.zepto.product.repository.ProductRepository;
import com.zepto.security.JwtService;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.repository.VendorRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates persistent test data directly through repositories. */
@TestComponent
public class TestDataFactory {

  /** Password of every user created here. */
  public static final String PASSWORD = "Test@12345";

  private static final AtomicInteger SEQUENCE = new AtomicInteger();

  private final UserRepository users;
  private final VendorRepository vendors;
  private final CategoryRepository categories;
  private final ProductRepository products;
  private final InventoryRepository inventories;
  private final CouponRepository coupons;
  private final DeliveryPartnerRepository partners;
  private final PasswordEncoder passwordEncoder;
  private final JwtService jwtService;
  private final TransactionTemplate tx;
  private String passwordHash;

  @Autowired private AddressService addressService;
  @Autowired private CartService cartService;
  @Autowired private OrderService orderService;

  /**
   * Creates the factory.
   *
   * @param users users
   * @param vendors vendors
   * @param categories categories
   * @param products products
   * @param inventories inventories
   * @param coupons coupons
   * @param partners delivery partners
   * @param passwordEncoder password encoder
   * @param jwtService token service
   * @param tx transaction template
   */
  @SuppressWarnings("checkstyle:ParameterNumber")
  public TestDataFactory(
      UserRepository users,
      VendorRepository vendors,
      CategoryRepository categories,
      ProductRepository products,
      InventoryRepository inventories,
      CouponRepository coupons,
      DeliveryPartnerRepository partners,
      PasswordEncoder passwordEncoder,
      JwtService jwtService,
      TransactionTemplate tx) {
    this.users = users;
    this.vendors = vendors;
    this.categories = categories;
    this.products = products;
    this.inventories = inventories;
    this.coupons = coupons;
    this.partners = partners;
    this.passwordEncoder = passwordEncoder;
    this.jwtService = jwtService;
    this.tx = tx;
  }

  /**
   * Creates an enabled user with {@link #PASSWORD}.
   *
   * @param role the role
   * @return the user
   */
  public User user(UserRole role) {
    int n = SEQUENCE.incrementAndGet();
    if (passwordHash == null) {
      passwordHash = passwordEncoder.encode(PASSWORD);
    }
    return users.save(
        User.builder()
            .firstName("Test")
            .lastName(role.name().toLowerCase(java.util.Locale.ROOT) + n)
            .email(role.name().toLowerCase(java.util.Locale.ROOT) + n + "@example.com")
            .phone(String.valueOf(9_000_000_000L + n * 7L))
            .passwordHash(passwordHash)
            .role(role)
            .build());
  }

  /**
   * Returns a bearer header value for the user.
   *
   * @param user the user
   * @return {@code Bearer <token>}
   */
  public String bearer(User user) {
    return "Bearer "
        + jwtService.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
  }

  /**
   * Creates a vendor account in the given status.
   *
   * @param status vendor status
   * @return the vendor
   */
  public Vendor vendor(VendorStatus status) {
    User user = user(UserRole.VENDOR);
    int n = SEQUENCE.incrementAndGet();
    Vendor vendor =
        Vendor.builder()
            .shopName("Shop " + n)
            .gstNumber(String.format("27AAPFU%04dR1Z5", n % 10_000))
            .businessType(BusinessType.GROCERY)
            .user(user)
            .build();
    if (status == VendorStatus.APPROVED || status == VendorStatus.SUSPENDED) {
      vendor.changeStatus(VendorStatus.APPROVED, null, null, Instant.now());
    }
    if (status == VendorStatus.SUSPENDED || status == VendorStatus.REJECTED) {
      vendor.changeStatus(status, "test", null, Instant.now());
    }
    return vendors.save(vendor);
  }

  /**
   * Creates an active category.
   *
   * @return the category
   */
  public Category category() {
    int n = SEQUENCE.incrementAndGet();
    return categories.save(
        Category.builder()
            .name("Category " + n)
            .description("Test category")
            .imageUrl("https://images.example.com/c" + n + ".jpg")
            .build());
  }

  /**
   * Creates an active product with stock.
   *
   * @param category its category
   * @param vendor owning vendor, or {@code null}
   * @param price list price
   * @param stock units in stock
   * @return the product
   */
  public Product product(Category category, Vendor vendor, String price, int stock) {
    return tx.execute(
        s -> {
          int n = SEQUENCE.incrementAndGet();
          Product product =
              products.save(
                  Product.builder()
                      .name("Product " + n)
                      .description("Test product")
                      .price(new BigDecimal(price))
                      .brand("Brand")
                      .unit("1 pc")
                      .category(category)
                      .vendor(vendor)
                      .build());
          inventories.save(new Inventory(product, stock, 2, "MAIN"));
          return product;
        });
  }

  /**
   * Creates an active coupon valid for a day.
   *
   * @param code coupon code
   * @param type discount type
   * @param value discount value
   * @param minimum minimum order amount
   * @return the coupon
   */
  public Coupon coupon(String code, DiscountType type, String value, String minimum) {
    return coupons.save(
        Coupon.builder()
            .code(code)
            .description("Test coupon")
            .discountType(type)
            .discountValue(new BigDecimal(value))
            .minimumOrderAmount(new BigDecimal(minimum))
            .expiresAt(Instant.now().plus(1, ChronoUnit.DAYS))
            .perUserLimit(1)
            .build());
  }

  /**
   * Creates an available delivery partner.
   *
   * @return the partner
   */
  public DeliveryPartner partner() {
    return partners.save(new DeliveryPartner(user(UserRole.DELIVERY_PARTNER), "KA01AB1234"));
  }

  /**
   * Places an order of one product for a customer, through the real services.
   *
   * @param customer the customer
   * @param product the product
   * @param quantity units
   * @return the order id
   */
  public long placeOrder(User customer, Product product, int quantity) {
    long addressId =
        addressService
            .create(
                customer.getId(),
                new AddressRequest(
                    "Customer",
                    "9876543210",
                    "1",
                    "Street",
                    null,
                    "Chennai",
                    "Tamil Nadu",
                    "600001",
                    AddressType.HOME,
                    true))
            .id();
    cartService.addItem(customer.getId(), new CartItemRequest(product.getId(), quantity));
    return orderService
        .placeOrder(customer.getId(), new PlaceOrderRequest(addressId, null), null)
        .id();
  }

  /**
   * Places an order and marks it paid, then moves it through the given statuses.
   *
   * @param customer the customer
   * @param product the product
   * @param then statuses to move to after payment, in order
   * @return the order id
   */
  public long paidOrder(User customer, Product product, OrderStatus... then) {
    long orderId = placeOrder(customer, product, 1);
    tx.executeWithoutResult(s -> orderService.markPaid(orderId));
    for (OrderStatus status : then) {
      tx.executeWithoutResult(
          s -> {
            Order order = orderService.require(orderId);
            order.transitionTo(status, Instant.now());
          });
    }
    return orderId;
  }
}

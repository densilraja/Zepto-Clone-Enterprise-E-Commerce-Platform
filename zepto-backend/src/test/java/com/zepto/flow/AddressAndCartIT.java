package com.zepto.flow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.address.dto.AddressRequest;
import com.zepto.address.entity.AddressType;
import com.zepto.cart.dto.ApplyCouponRequest;
import com.zepto.cart.dto.CartItemRequest;
import com.zepto.cart.dto.CartQuantityRequest;
import com.zepto.category.entity.Category;
import com.zepto.coupon.entity.DiscountType;
import com.zepto.product.entity.Product;
import com.zepto.support.IntegrationTest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Address book and cart operations. */
class AddressAndCartIT extends IntegrationTest {

  private User customer;

  @BeforeEach
  void setUp() {
    customer = data.user(UserRole.USER);
  }

  @Test
  void addressBookKeepsExactlyOneDefault() throws Exception {
    long home =
        idFrom(
            create("Home", false).andExpect(jsonPath("$.data.defaultAddress").value(true)), "/id");
    long office =
        idFrom(
            create("Office", false).andExpect(jsonPath("$.data.defaultAddress").value(false)),
            "/id");

    call(put("/api/v1/addresses/" + office + "/default"), customer, null)
        .andExpect(jsonPath("$.data.defaultAddress").value(true));
    call(get("/api/v1/addresses/" + home), customer, null)
        .andExpect(jsonPath("$.data.defaultAddress").value(false));
    call(put("/api/v1/addresses/" + home), customer, address("Home 2", true))
        .andExpect(jsonPath("$.data.fullName").value("Home 2"))
        .andExpect(jsonPath("$.data.defaultAddress").value(true));
    call(get("/api/v1/addresses"), customer, null)
        .andExpect(jsonPath("$.data.length()").value(2))
        .andExpect(jsonPath("$.data[0].id").value(home));

    call(delete("/api/v1/addresses/" + home), customer, null).andExpect(status().isOk());
    call(get("/api/v1/addresses"), customer, null)
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].defaultAddress").value(true));
    call(delete("/api/v1/addresses/" + office), customer, null).andExpect(status().isOk());

    User other = data.user(UserRole.USER);
    call(get("/api/v1/addresses/" + office), other, null).andExpect(status().isNotFound());
  }

  @Test
  void addressBookIsLimitedAndValidated() throws Exception {
    for (int i = 0; i < 10; i++) {
      create("A" + i, false).andExpect(status().isCreated());
    }
    create("Eleventh", false)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));
    AddressRequest bad =
        new AddressRequest("X", "123", "1", "S", null, "C", "S", "12", AddressType.HOME, false);
    call(post("/api/v1/addresses"), customer, bad).andExpect(status().isBadRequest());
  }

  @Test
  void cartLifecycle() throws Exception {
    Category category = data.category();
    Product apple = data.product(category, null, "40.00", 100);
    Product milk = data.product(category, null, "30.00", 2);
    data.coupon("BIG", DiscountType.FIXED, "10.00", "1000.00");
    data.coupon("TEN", DiscountType.PERCENTAGE, "10", "80.00");

    call(get("/api/v1/cart"), customer, null).andExpect(jsonPath("$.data.totalItems").value(0));
    call(put("/api/v1/cart/items/" + apple.getId()), customer, new CartQuantityRequest(2))
        .andExpect(status().isNotFound());
    call(post("/api/v1/cart/coupon"), customer, new ApplyCouponRequest("TEN"))
        .andExpect(jsonPath("$.errorCode").value("CART_EMPTY"));

    call(post("/api/v1/cart/items"), customer, new CartItemRequest(apple.getId(), 1));
    call(post("/api/v1/cart/items"), customer, new CartItemRequest(apple.getId(), 2))
        .andExpect(jsonPath("$.data.items[0].quantity").value(3));
    call(post("/api/v1/cart/items"), customer, new CartItemRequest(milk.getId(), 2))
        .andExpect(jsonPath("$.data.totalItems").value(5))
        .andExpect(jsonPath("$.data.subtotal").value(180.00));
    call(post("/api/v1/cart/items"), customer, new CartItemRequest(milk.getId(), 1))
        .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_STOCK"));
    call(put("/api/v1/cart/items/" + apple.getId()), customer, new CartQuantityRequest(50))
        .andExpect(jsonPath("$.data.subtotal").value(2060.00));
    call(post("/api/v1/cart/items"), customer, new CartItemRequest(apple.getId(), 1))
        .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));
    call(put("/api/v1/cart/items/" + apple.getId()), customer, new CartQuantityRequest(1))
        .andExpect(jsonPath("$.data.subtotal").value(100.00));

    call(post("/api/v1/cart/coupon"), customer, new ApplyCouponRequest("BIG"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("COUPON_NOT_APPLICABLE"));
    call(post("/api/v1/cart/coupon"), customer, new ApplyCouponRequest("ten"))
        .andExpect(jsonPath("$.data.discount").value(10.00))
        .andExpect(jsonPath("$.data.total").value(90.00));
    // Removing items below the minimum keeps the code but explains why it no longer applies.
    call(delete("/api/v1/cart/items/" + apple.getId()), customer, null)
        .andExpect(jsonPath("$.data.couponCode").value("TEN"))
        .andExpect(jsonPath("$.data.couponMessage").isNotEmpty())
        .andExpect(jsonPath("$.data.discount").value(0));
    call(delete("/api/v1/cart/items/" + apple.getId()), customer, null)
        .andExpect(status().isNotFound());
    call(delete("/api/v1/cart/coupon"), customer, null)
        .andExpect(jsonPath("$.data.couponCode").doesNotExist());
    call(delete("/api/v1/cart"), customer, null).andExpect(status().isOk());
    call(get("/api/v1/cart"), customer, null).andExpect(jsonPath("$.data.items").isEmpty());

    call(post("/api/v1/cart/items"), customer, new CartItemRequest(999_999L, 1))
        .andExpect(status().isNotFound());
  }

  private org.springframework.test.web.servlet.ResultActions create(String name, boolean dflt)
      throws Exception {
    return call(post("/api/v1/addresses"), customer, address(name, dflt));
  }

  private static AddressRequest address(String name, boolean dflt) {
    return new AddressRequest(
        name,
        "9876543210",
        "4",
        "Ring Road",
        "Near park",
        "Mumbai",
        "Maharashtra",
        "400001",
        AddressType.OFFICE,
        dflt);
  }
}

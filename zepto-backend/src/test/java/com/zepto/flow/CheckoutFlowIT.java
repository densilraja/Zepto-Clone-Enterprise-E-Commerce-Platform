package com.zepto.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.zepto.address.dto.AddressRequest;
import com.zepto.address.entity.AddressType;
import com.zepto.cart.dto.ApplyCouponRequest;
import com.zepto.cart.dto.CartItemRequest;
import com.zepto.category.entity.Category;
import com.zepto.coupon.entity.DiscountType;
import com.zepto.delivery.dto.AssignDeliveryRequest;
import com.zepto.delivery.dto.CreateDeliveryPartnerRequest;
import com.zepto.delivery.dto.UpdateDeliveryStatusRequest;
import com.zepto.delivery.entity.DeliveryStatus;
import com.zepto.order.dto.CancelOrderRequest;
import com.zepto.order.dto.PlaceOrderRequest;
import com.zepto.order.dto.UpdateOrderStatusRequest;
import com.zepto.order.entity.OrderStatus;
import com.zepto.payment.dto.CreatePaymentRequest;
import com.zepto.payment.dto.VerifyPaymentRequest;
import com.zepto.product.entity.Product;
import com.zepto.support.IntegrationTest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * The whole purchase: cart, coupon, order, payment, store processing, delivery, tracking and the
 * dashboards, through the public API.
 */
class CheckoutFlowIT extends IntegrationTest {

  private static final String SIGNATURE = "a".repeat(64);

  private User admin;
  private User customer;
  private Vendor vendor;
  private Product product;

  @BeforeEach
  void setUp() {
    admin = data.user(UserRole.ADMIN);
    customer = data.user(UserRole.USER);
    vendor = data.vendor(VendorStatus.APPROVED);
    Category category = data.category();
    product = data.product(category, vendor, "100.00", 5);
    data.coupon("FLAT20", DiscountType.FIXED, "20.00", "100.00");
    given(paymentGateway.createOrder(anyString(), anyLong(), eq("INR"))).willReturn("order_TEST1");
    given(paymentGateway.publicKeyId()).willReturn("rzp_test_placeholder");
  }

  @Test
  void customerBuysAndReceivesAnOrder() throws Exception {
    long addressId = createAddress();

    call(post("/api/v1/cart/items"), customer, new CartItemRequest(product.getId(), 3))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.subtotal").value(300.00));
    call(post("/api/v1/cart/coupon"), customer, new ApplyCouponRequest("FLAT20"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.discount").value(20.00))
        .andExpect(jsonPath("$.data.total").value(280.00));

    String body =
        call(
                post("/api/v1/orders").header("Idempotency-Key", "key-1"),
                customer,
                new PlaceOrderRequest(addressId, null))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andExpect(jsonPath("$.data.status").value("PENDING_PAYMENT"))
            .andExpect(jsonPath("$.data.totalAmount").value(280.00))
            .andExpect(jsonPath("$.data.couponCode").value("FLAT20"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long orderId = ((Number) JsonPath.read(body, "$.data.id")).longValue();

    // A retry with the same key returns the same order instead of a second one.
    call(
            post("/api/v1/orders").header("Idempotency-Key", "key-1"),
            customer,
            new PlaceOrderRequest(addressId, null))
        .andExpect(jsonPath("$.data.id").value(orderId));
    assertThat(jdbc.queryForObject("select count(*) from orders", Long.class)).isEqualTo(1);

    call(get("/api/v1/cart"), customer, null).andExpect(jsonPath("$.data.items").isEmpty());
    assertInventory(5, 3);

    call(post("/api/v1/payments"), customer, new CreatePaymentRequest(orderId))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.razorpayOrderId").value("order_TEST1"))
        .andExpect(jsonPath("$.data.amount").value(280.00))
        .andExpect(jsonPath("$.data.razorpayKeyId").value("rzp_test_placeholder"));

    given(paymentGateway.isPaymentSignatureValid("order_TEST1", "pay_TEST1", SIGNATURE))
        .willReturn(true);
    VerifyPaymentRequest verify = new VerifyPaymentRequest("order_TEST1", "pay_TEST1", SIGNATURE);
    call(post("/api/v1/payments/verify"), customer, verify)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("SUCCESS"));
    // Verifying twice is harmless.
    call(post("/api/v1/payments/verify"), customer, verify)
        .andExpect(jsonPath("$.data.status").value("SUCCESS"));
    assertInventory(2, 0);

    User vendorUser = vendor.getUser();
    for (OrderStatus next : new OrderStatus[] {OrderStatus.CONFIRMED, OrderStatus.PACKED}) {
      call(
              put("/api/v1/manage/orders/" + orderId + "/status"),
              vendorUser,
              new UpdateOrderStatusRequest(next))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.status").value(next.name()));
    }

    String partnerBody =
        call(
                post("/api/v1/admin/delivery-partners"),
                admin,
                new CreateDeliveryPartnerRequest(
                    "Ravi", "Kumar", "ravi@example.com", "9123456780", "Rider@2024x", "KA01AB1234"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.available").value(true))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long partnerId = ((Number) JsonPath.read(partnerBody, "$.data.id")).longValue();
    String deliveryBody =
        call(post("/api/v1/admin/deliveries"), admin, new AssignDeliveryRequest(orderId, partnerId))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.status").value("ASSIGNED"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long deliveryId = ((Number) JsonPath.read(deliveryBody, "$.data.id")).longValue();

    String partnerToken = login("ravi@example.com", "Rider@2024x");
    for (DeliveryStatus next :
        new DeliveryStatus[] {DeliveryStatus.PICKED_UP, DeliveryStatus.DELIVERED}) {
      mvc.perform(
              put("/api/v1/deliveries/me/" + deliveryId + "/status")
                  .header("Authorization", partnerToken)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(toJson(new UpdateDeliveryStatusRequest(next, null))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.status").value(next.name()));
    }

    call(get("/api/v1/orders/" + orderId), customer, null)
        .andExpect(jsonPath("$.data.status").value("DELIVERED"))
        .andExpect(jsonPath("$.data.deliveredAt").exists());
    call(get("/api/v1/orders/" + orderId + "/tracking"), customer, null)
        .andExpect(jsonPath("$.data.events.length()").value(3))
        .andExpect(jsonPath("$.data.partnerName").value("Ravi Kumar"));
    call(get("/api/v1/orders"), customer, null)
        .andExpect(jsonPath("$.data.content.length()").value(1))
        .andExpect(jsonPath("$.data.totalElements").value(1));

    call(get("/api/v1/admin/analytics/overview"), admin, null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.sales.revenue").value(280.00))
        .andExpect(jsonPath("$.data.sales.orders").value(1))
        .andExpect(jsonPath("$.data.sales.unitsSold").value(3))
        .andExpect(jsonPath("$.data.customers").value(1));
    call(get("/api/v1/admin/analytics/sales"), admin, null)
        .andExpect(jsonPath("$.data.length()").value(30));
    call(get("/api/v1/vendors/me/analytics/overview"), vendorUser, null)
        .andExpect(jsonPath("$.data.sales.revenue").value(300.00))
        .andExpect(jsonPath("$.data.lowStockProducts").value(1));
    call(get("/api/v1/vendors/me/analytics/top-products?limit=5"), vendorUser, null)
        .andExpect(jsonPath("$.data[0].productId").value(product.getId()))
        .andExpect(jsonPath("$.data[0].unitsSold").value(3));
    call(get("/api/v1/vendors/me/analytics/sales"), vendorUser, null)
        .andExpect(jsonPath("$.data.length()").value(30));
    call(get("/api/v1/admin/analytics/top-products"), admin, null)
        .andExpect(jsonPath("$.data[0].revenue").value(300.00));
  }

  @Test
  void cancellingAnUnpaidOrderReleasesStockAndCoupon() throws Exception {
    long addressId = createAddress();
    call(post("/api/v1/cart/items"), customer, new CartItemRequest(product.getId(), 2))
        .andExpect(status().isOk());
    String body =
        call(post("/api/v1/orders"), customer, new PlaceOrderRequest(addressId, "FLAT20"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    long orderId = ((Number) JsonPath.read(body, "$.data.id")).longValue();
    assertInventory(5, 2);

    call(
            post("/api/v1/orders/" + orderId + "/cancel"),
            customer,
            new CancelOrderRequest("Changed my mind"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("CANCELLED"))
        .andExpect(jsonPath("$.data.cancellationReason").value("Changed my mind"));
    assertInventory(5, 0);
    assertThat(jdbc.queryForObject("select times_used from coupons", Integer.class)).isZero();

    call(post("/api/v1/orders/" + orderId + "/cancel"), customer, null)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("INVALID_STATE_TRANSITION"));
  }

  @Test
  void orderingMoreThanTheStockIsRejected() throws Exception {
    long addressId = createAddress();
    call(post("/api/v1/cart/items"), customer, new CartItemRequest(product.getId(), 6))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_STOCK"));
    call(post("/api/v1/orders"), customer, new PlaceOrderRequest(addressId, null))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("CART_EMPTY"));
  }

  @Test
  void customersCannotSeeOtherCustomersOrders() throws Exception {
    long addressId = createAddress();
    call(post("/api/v1/cart/items"), customer, new CartItemRequest(product.getId(), 1));
    String body =
        call(post("/api/v1/orders"), customer, new PlaceOrderRequest(addressId, null))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long orderId = ((Number) JsonPath.read(body, "$.data.id")).longValue();

    User other = data.user(UserRole.USER);
    call(get("/api/v1/orders/" + orderId), other, null).andExpect(status().isNotFound());
    call(post("/api/v1/payments"), other, new CreatePaymentRequest(orderId))
        .andExpect(status().isNotFound());
    Vendor otherVendor = data.vendor(VendorStatus.APPROVED);
    call(get("/api/v1/manage/orders/" + orderId), otherVendor.getUser(), null)
        .andExpect(status().isNotFound());
    call(get("/api/v1/manage/orders/" + orderId), admin, null).andExpect(status().isOk());
  }

  @Test
  void invalidPaymentSignatureFailsThePayment() throws Exception {
    long addressId = createAddress();
    call(post("/api/v1/cart/items"), customer, new CartItemRequest(product.getId(), 1));
    String body =
        call(post("/api/v1/orders"), customer, new PlaceOrderRequest(addressId, null))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long orderId = ((Number) JsonPath.read(body, "$.data.id")).longValue();
    call(post("/api/v1/payments"), customer, new CreatePaymentRequest(orderId))
        .andExpect(status().isCreated());

    call(
            post("/api/v1/payments/verify"),
            customer,
            new VerifyPaymentRequest("order_TEST1", "pay_BAD", SIGNATURE))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("PAYMENT_VERIFICATION_FAILED"));
    call(get("/api/v1/payments/orders/" + orderId), customer, null)
        .andExpect(jsonPath("$.data.status").value("FAILED"));
    call(get("/api/v1/orders/" + orderId), customer, null)
        .andExpect(jsonPath("$.data.status").value("PAYMENT_FAILED"));
    assertInventory(5, 0);
  }

  private long createAddress() throws Exception {
    AddressRequest request =
        new AddressRequest(
            "Test Customer",
            "9876543210",
            "12B",
            "MG Road",
            null,
            "Bengaluru",
            "Karnataka",
            "560001",
            AddressType.HOME,
            true);
    String body =
        call(post("/api/v1/addresses"), customer, request)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return ((Number) JsonPath.read(body, "$.data.id")).longValue();
  }

  private void assertInventory(int total, int reserved) throws Exception {
    call(get("/api/v1/manage/inventory/products/" + product.getId()), admin, null)
        .andExpect(jsonPath("$.data.totalQuantity").value(total))
        .andExpect(jsonPath("$.data.reservedQuantity").value(reserved));
  }

  private String login(String email, String password) throws Exception {
    String body =
        mvc.perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return "Bearer " + JsonPath.read(body, "$.data.accessToken");
  }
}

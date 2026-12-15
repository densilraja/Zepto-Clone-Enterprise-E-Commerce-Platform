package com.zepto.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.delivery.dto.AssignDeliveryRequest;
import com.zepto.delivery.dto.CreateDeliveryPartnerRequest;
import com.zepto.delivery.dto.UpdateDeliveryStatusRequest;
import com.zepto.delivery.entity.DeliveryPartner;
import com.zepto.delivery.entity.DeliveryStatus;
import com.zepto.order.dto.UpdateOrderStatusRequest;
import com.zepto.order.entity.OrderStatus;
import com.zepto.order.service.OrderService;
import com.zepto.product.entity.Product;
import com.zepto.support.IntegrationTest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Staff order handling, payment expiry and delivery edge cases. */
class OrderAndDeliveryOpsIT extends IntegrationTest {

  @Autowired private OrderService orderService;

  private User admin;
  private User customer;
  private Vendor vendor;
  private Product product;

  @BeforeEach
  void setUp() {
    admin = data.user(UserRole.ADMIN);
    customer = data.user(UserRole.USER);
    vendor = data.vendor(VendorStatus.APPROVED);
    product = data.product(data.category(), vendor, "80.00", 20);
  }

  @Test
  void staffListOrdersAndRolesLimitTransitions() throws Exception {
    long orderId = data.paidOrder(customer, product);
    User vendorUser = vendor.getUser();

    call(get("/api/v1/manage/orders?status=PAYMENT_SUCCESS"), vendorUser, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));
    call(get("/api/v1/manage/orders"), admin, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));
    call(get("/api/v1/manage/orders"), data.vendor(VendorStatus.APPROVED).getUser(), null)
        .andExpect(jsonPath("$.data.totalElements").value(0));

    call(
            put("/api/v1/manage/orders/" + orderId + "/status"),
            vendorUser,
            new UpdateOrderStatusRequest(OrderStatus.DELIVERED))
        .andExpect(status().isForbidden());
    call(
            put("/api/v1/manage/orders/" + orderId + "/status"),
            admin,
            new UpdateOrderStatusRequest(OrderStatus.PACKED))
        .andExpect(status().isUnprocessableEntity());
    call(
            put("/api/v1/manage/orders/" + orderId + "/status"),
            admin,
            new UpdateOrderStatusRequest(OrderStatus.CANCELLED))
        .andExpect(jsonPath("$.data.status").value("CANCELLED"))
        .andExpect(jsonPath("$.data.cancellationReason").value("Cancelled by staff"));
  }

  @Test
  void unpaidOrdersExpire() throws Exception {
    long orderId = data.placeOrder(customer, product, 4);
    long later = data.placeOrder(data.user(UserRole.USER), product, 1);
    jdbc.update(
        "update orders set payment_due_at = timestampadd(MINUTE, -1, utc_timestamp(6)) where id = ?",
        orderId);

    assertThat(orderService.expireUnpaidOrders()).isEqualTo(1);
    assertThat(orderService.expireUnpaidOrders()).isZero();
    assertThat(orderStatus(orderId)).isEqualTo("PAYMENT_FAILED");
    assertThat(orderStatus(later)).isEqualTo("PENDING_PAYMENT");
    assertThat(jdbc.queryForObject("select reserved_quantity from inventory", Integer.class))
        .isEqualTo(1);
  }

  @Test
  void deliveryRulesAreEnforced() throws Exception {
    long notPacked = data.paidOrder(customer, product, OrderStatus.CONFIRMED);
    long packed = data.paidOrder(customer, product, OrderStatus.CONFIRMED, OrderStatus.PACKED);
    long packed2 = data.paidOrder(customer, product, OrderStatus.CONFIRMED, OrderStatus.PACKED);
    DeliveryPartner partner = data.partner();

    call(
            post("/api/v1/admin/deliveries"),
            admin,
            new AssignDeliveryRequest(notPacked, partner.getId()))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("INVALID_STATE_TRANSITION"));
    call(post("/api/v1/admin/deliveries"), admin, new AssignDeliveryRequest(packed, 999_999L))
        .andExpect(status().isNotFound());
    call(
            post("/api/v1/admin/deliveries"),
            admin,
            new AssignDeliveryRequest(999_999L, partner.getId()))
        .andExpect(status().isNotFound());
    call(
            post("/api/v1/admin/deliveries"),
            admin,
            new AssignDeliveryRequest(packed, partner.getId()))
        .andExpect(status().isCreated());
    call(
            post("/api/v1/admin/deliveries"),
            admin,
            new AssignDeliveryRequest(packed, partner.getId()))
        .andExpect(status().isConflict());
    call(
            post("/api/v1/admin/deliveries"),
            admin,
            new AssignDeliveryRequest(packed2, partner.getId()))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));

    call(get("/api/v1/admin/delivery-partners?available=false"), admin, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));
    call(get("/api/v1/admin/deliveries/orders/" + packed), admin, null)
        .andExpect(jsonPath("$.data.status").value("ASSIGNED"));
    call(get("/api/v1/admin/deliveries/orders/" + notPacked), admin, null)
        .andExpect(status().isNotFound());

    User partnerUser = partner.getUser();
    long deliveryId =
        idFrom(
            call(get("/api/v1/deliveries/me"), partnerUser, null)
                .andExpect(jsonPath("$.data.totalElements").value(1)),
            "/content/0/id");
    call(
            put("/api/v1/deliveries/me/" + deliveryId + "/status"),
            partnerUser,
            new UpdateDeliveryStatusRequest(DeliveryStatus.DELIVERED, null))
        .andExpect(status().isUnprocessableEntity());
    call(
            put("/api/v1/deliveries/me/" + deliveryId + "/status"),
            partnerUser,
            new UpdateDeliveryStatusRequest(DeliveryStatus.CANCELLED, null))
        .andExpect(status().isUnprocessableEntity());
    User otherPartner = data.partner().getUser();
    call(
            put("/api/v1/deliveries/me/" + deliveryId + "/status"),
            otherPartner,
            new UpdateDeliveryStatusRequest(DeliveryStatus.PICKED_UP, "On my way"))
        .andExpect(status().isNotFound());
    call(get("/api/v1/deliveries/me"), data.user(UserRole.DELIVERY_PARTNER), null)
        .andExpect(status().isNotFound());

    call(get("/api/v1/orders/" + packed + "/tracking"), data.user(UserRole.USER), null)
        .andExpect(status().isNotFound());

    // Cancelling the order cancels the delivery and frees the partner.
    call(
            put("/api/v1/manage/orders/" + packed + "/status"),
            admin,
            new UpdateOrderStatusRequest(OrderStatus.CANCELLED))
        .andExpect(status().isOk());
    call(get("/api/v1/orders/" + packed + "/tracking"), customer, null)
        .andExpect(jsonPath("$.data.status").value("CANCELLED"))
        .andExpect(jsonPath("$.data.events.length()").value(2));
    call(get("/api/v1/admin/delivery-partners?available=true"), admin, null)
        .andExpect(jsonPath("$.data.totalElements").value(2));
  }

  @Test
  void partnerAccountsMustBeUnique() throws Exception {
    CreateDeliveryPartnerRequest request =
        new CreateDeliveryPartnerRequest(
            "Ravi", "K", customer.getEmail(), "9123456789", "Rider@2024x", "KA01AB1234");
    call(post("/api/v1/admin/delivery-partners"), admin, request).andExpect(status().isConflict());
  }

  private String orderStatus(long orderId) {
    return jdbc.queryForObject(
        "select order_status from orders where id = ?", String.class, orderId);
  }
}

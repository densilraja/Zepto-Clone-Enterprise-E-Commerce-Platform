package com.zepto.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.cart.dto.CartItemRequest;
import com.zepto.order.dto.PlaceOrderRequest;
import com.zepto.payment.dto.CreatePaymentRequest;
import com.zepto.product.entity.Product;
import com.zepto.support.IntegrationTest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Razorpay webhooks and refunds. */
class PaymentWebhookIT extends IntegrationTest {

  private User customer;
  private User admin;
  private long orderId;

  @BeforeEach
  void placeOrderWithPayment() throws Exception {
    customer = data.user(UserRole.USER);
    admin = data.user(UserRole.ADMIN);
    Product product = data.product(data.category(), null, "250.00", 10);
    given(paymentGateway.createOrder(anyString(), anyLong(), eq("INR"))).willReturn("order_W1");
    given(paymentGateway.isWebhookSignatureValid(anyString(), eq("good"))).willReturn(true);
    given(paymentGateway.refund(eq("pay_W1"), anyLong())).willReturn("rfnd_W1");

    String address =
        mvc.perform(
                post("/api/v1/addresses")
                    .header("Authorization", data.bearer(customer))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"fullName\":\"A B\",\"phoneNumber\":\"9876543210\",\"houseNumber\":\"1\","
                            + "\"street\":\"Main\",\"city\":\"Pune\",\"state\":\"MH\","
                            + "\"pincode\":\"411001\",\"addressType\":\"HOME\"}"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    long addressId = json.readTree(address).path("data").get("id").asLong();
    call(post("/api/v1/cart/items"), customer, new CartItemRequest(product.getId(), 2));
    String order =
        call(post("/api/v1/orders"), customer, new PlaceOrderRequest(addressId, null))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    orderId = json.readTree(order).path("data").get("id").asLong();
    call(post("/api/v1/payments"), customer, new CreatePaymentRequest(orderId))
        .andExpect(status().isCreated());
  }

  @Test
  void capturedWebhookMarksTheOrderPaidAndDuplicatesAreIgnored() throws Exception {
    String payload = paymentEvent("payment.captured");
    webhook(payload, "evt_1").andExpect(status().isAccepted());
    webhook(payload, "evt_1").andExpect(status().isAccepted());

    call(get("/api/v1/payments/orders/" + orderId), customer, null)
        .andExpect(jsonPath("$.data.status").value("SUCCESS"))
        .andExpect(jsonPath("$.data.method").value("upi"));
    assertThat(jdbc.queryForObject("select count(*) from payment_webhook_events", Long.class))
        .isEqualTo(1);
    assertThat(orderStatus()).isEqualTo("PAYMENT_SUCCESS");
  }

  @Test
  void failedWebhookFailsThePaymentAndReleasesStock() throws Exception {
    webhook(paymentEvent("payment.failed"), null).andExpect(status().isAccepted());

    assertThat(orderStatus()).isEqualTo("PAYMENT_FAILED");
    assertThat(jdbc.queryForObject("select reserved_quantity from inventory", Integer.class))
        .isZero();
  }

  @Test
  void webhookWithBadSignatureIsRejected() throws Exception {
    mvc.perform(
            post("/api/v1/payments/webhook")
                .header("X-Razorpay-Signature", "bad")
                .contentType(MediaType.APPLICATION_JSON)
                .content(paymentEvent("payment.captured")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("INVALID_WEBHOOK_SIGNATURE"));
    assertThat(orderStatus()).isEqualTo("PENDING_PAYMENT");
  }

  @Test
  void unknownEventsAreStoredAndIgnored() throws Exception {
    webhook("{\"event\":\"order.paid\",\"payload\":{}}", "evt_x").andExpect(status().isAccepted());
    assertThat(orderStatus()).isEqualTo("PENDING_PAYMENT");
  }

  @Test
  void cancellingAPaidOrderRefundsIt() throws Exception {
    webhook(paymentEvent("payment.captured"), "evt_cap").andExpect(status().isAccepted());

    call(post("/api/v1/orders/" + orderId + "/cancel"), customer, null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(
            () ->
                assertThat(jdbc.queryForObject("select payment_status from payments", String.class))
                    .isEqualTo("REFUND_PENDING"));
    verify(paymentGateway).refund(eq("pay_W1"), eq(50_000L));
    // Stock of a paid order goes back on the shelf.
    assertThat(jdbc.queryForObject("select total_quantity from inventory", Integer.class))
        .isEqualTo(10);

    webhook(
            "{\"event\":\"refund.processed\",\"payload\":{\"refund\":{\"entity\":"
                + "{\"id\":\"rfnd_W1\",\"payment_id\":\"pay_W1\"}}}}",
            "evt_ref")
        .andExpect(status().isAccepted());
    assertThat(orderStatus()).isEqualTo("REFUNDED");
    call(get("/api/v1/admin/payments?status=REFUNDED"), admin, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));
  }

  @Test
  void adminCanTriggerARefundAndItIsANoOpForUnpaidOrders() throws Exception {
    call(post("/api/v1/admin/payments/orders/" + orderId + "/refund"), admin, null)
        .andExpect(status().isAccepted());
    assertThat(jdbc.queryForObject("select payment_status from payments", String.class))
        .isEqualTo("CREATED");
  }

  private String paymentEvent(String type) {
    return "{\"event\":\""
        + type
        + "\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_W1\",\"order_id\":\"order_W1\","
        + "\"method\":\"upi\",\"error_description\":\"Card declined\"}}}}";
  }

  private String orderStatus() {
    return jdbc.queryForObject("select order_status from orders", String.class);
  }

  private ResultActions webhook(String payload, String eventId) throws Exception {
    var request =
        post("/api/v1/payments/webhook")
            .header("X-Razorpay-Signature", "good")
            .contentType(MediaType.APPLICATION_JSON)
            .content(payload);
    if (eventId != null) {
      request.header("X-Razorpay-Event-Id", eventId);
    }
    return mvc.perform(request);
  }
}

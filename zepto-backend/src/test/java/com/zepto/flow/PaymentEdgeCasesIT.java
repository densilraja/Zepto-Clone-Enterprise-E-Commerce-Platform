package com.zepto.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.payment.dto.CreatePaymentRequest;
import com.zepto.payment.dto.VerifyPaymentRequest;
import com.zepto.product.entity.Product;
import com.zepto.support.IntegrationTest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Payment requests that must be refused or treated as no-ops. */
class PaymentEdgeCasesIT extends IntegrationTest {

  private static final String SIG = "b".repeat(64);

  private User customer;
  private Product product;

  @BeforeEach
  void setUp() {
    customer = data.user(UserRole.USER);
    product = data.product(data.category(), null, "99.00", 10);
    given(paymentGateway.createOrder(anyString(), anyLong(), eq("INR"))).willReturn("order_E1");
    given(paymentGateway.isWebhookSignatureValid(anyString(), eq("ok"))).willReturn(true);
  }

  @Test
  void creatingAPaymentTwiceReturnsTheSameOne() throws Exception {
    long orderId = data.placeOrder(customer, product, 1);
    call(post("/api/v1/payments"), customer, new CreatePaymentRequest(orderId))
        .andExpect(status().isCreated());
    call(post("/api/v1/payments"), customer, new CreatePaymentRequest(orderId))
        .andExpect(jsonPath("$.data.razorpayOrderId").value("order_E1"));
    assertThat(jdbc.queryForObject("select count(*) from payments", Long.class)).isEqualTo(1);
  }

  @Test
  void onlyPendingOrdersCanBePaid() throws Exception {
    long orderId = data.placeOrder(customer, product, 1);
    call(post("/api/v1/orders/" + orderId + "/cancel"), customer, null).andExpect(status().isOk());
    call(post("/api/v1/payments"), customer, new CreatePaymentRequest(orderId))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));
    call(get("/api/v1/payments/orders/" + orderId), customer, null)
        .andExpect(status().isNotFound());
  }

  @Test
  void verificationRules() throws Exception {
    long orderId = data.placeOrder(customer, product, 1);
    call(post("/api/v1/payments"), customer, new CreatePaymentRequest(orderId));

    call(
            post("/api/v1/payments/verify"),
            customer,
            new VerifyPaymentRequest("order_X", "pay_1", SIG))
        .andExpect(status().isNotFound());
    call(
            post("/api/v1/payments/verify"),
            data.user(UserRole.USER),
            new VerifyPaymentRequest("order_E1", "pay_1", SIG))
        .andExpect(status().isNotFound());

    given(paymentGateway.isPaymentSignatureValid("order_E1", "pay_1", SIG)).willReturn(true);
    call(
            post("/api/v1/payments/verify"),
            customer,
            new VerifyPaymentRequest("order_E1", "pay_1", SIG))
        .andExpect(jsonPath("$.data.status").value("SUCCESS"));
    call(
            post("/api/v1/payments/verify"),
            customer,
            new VerifyPaymentRequest("order_E1", "pay_2", SIG))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("PAYMENT_VERIFICATION_FAILED"));
    call(
            post("/api/v1/payments/verify"),
            customer,
            new VerifyPaymentRequest("order_E1", "pay_1", "not-hex"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void failedPaymentsCannotBeVerifiedLater() throws Exception {
    long orderId = data.placeOrder(customer, product, 1);
    call(post("/api/v1/payments"), customer, new CreatePaymentRequest(orderId));
    call(
            post("/api/v1/payments/verify"),
            customer,
            new VerifyPaymentRequest("order_E1", "pay_1", SIG))
        .andExpect(status().isUnprocessableEntity());
    call(
            post("/api/v1/payments/verify"),
            customer,
            new VerifyPaymentRequest("order_E1", "pay_1", SIG))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));
  }

  @Test
  void malformedWebhooksAndEventsWithoutIdsAreHandled() throws Exception {
    mvc.perform(
            post("/api/v1/payments/webhook")
                .header("X-Razorpay-Signature", "ok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{not json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));
    String event =
        "{\"event\":\"payment.captured\",\"created_at\":1,\"payload\":{\"payment\":{\"entity\":{\"id\":\"p\",\"order_id\":\"none\",\"method\":null}}}}";
    for (int i = 0; i < 2; i++) {
      mvc.perform(
              post("/api/v1/payments/webhook")
                  .header("X-Razorpay-Signature", "ok")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(event))
          .andExpect(status().isAccepted());
    }
    assertThat(jdbc.queryForObject("select count(*) from payment_webhook_events", Long.class))
        .isEqualTo(1);
    mvc.perform(post("/api/v1/payments/webhook").content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("MISSING_PARAMETER"));
  }
}

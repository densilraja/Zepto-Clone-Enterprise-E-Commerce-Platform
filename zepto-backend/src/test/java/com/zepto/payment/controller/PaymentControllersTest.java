package com.zepto.payment.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.payment.entity.PaymentStatus;
import com.zepto.payment.service.PaymentService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.support.Principals;
import com.zepto.user.entity.UserRole;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slices of the payment controllers. */
@ControllerTest({
  PaymentController.class,
  AdminPaymentController.class,
  PaymentWebhookController.class
})
class PaymentControllersTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private PaymentService service;

  @Test
  void customerPayments() throws Exception {
    given(service.createPayment(Principals.ID, 9L)).willReturn(Fixtures.payment());
    given(service.verifyPayment(eq(Principals.ID), any())).willReturn(Fixtures.payment());
    given(service.getForOrder(Principals.ID, 9L)).willReturn(Fixtures.payment());
    mvc.perform(
            post("/api/v1/payments")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderId\":9}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.razorpayKeyId").value("rzp_test"));
    mvc.perform(
            post("/api/v1/payments/verify")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"razorpayOrderId\":\"o\",\"razorpayPaymentId\":\"p\",\"razorpaySignature\":\""
                        + "a".repeat(64)
                        + "\"}"))
        .andExpect(status().isOk());
    mvc.perform(get("/api/v1/payments/orders/9").with(as(UserRole.USER)))
        .andExpect(status().isOk());
  }

  @Test
  void adminAndWebhook() throws Exception {
    given(service.list(eq(PaymentStatus.SUCCESS), any()))
        .willReturn(Fixtures.page(List.of(Fixtures.payment())));
    mvc.perform(get("/api/v1/admin/payments?status=SUCCESS").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk());
    mvc.perform(post("/api/v1/admin/payments/orders/9/refund").with(as(UserRole.ADMIN)))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.success").value(true));
    verify(service).refundOrder(9L);
    mvc.perform(
            post("/api/v1/payments/webhook")
                .header("X-Razorpay-Signature", "sig")
                .header("X-Razorpay-Event-Id", "e1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.success").value(true));
    verify(service).handleWebhook("{}", "sig", "e1");
  }
}

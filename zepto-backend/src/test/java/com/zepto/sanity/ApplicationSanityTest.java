package com.zepto.sanity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.auth.event.PasswordResetOtpEvent;
import com.zepto.common.crypto.AesGcmCryptoService;
import com.zepto.common.crypto.EncryptedPayload;
import com.zepto.common.crypto.EncryptionProperties;
import com.zepto.common.crypto.PayloadEncryptionException;
import com.zepto.common.crypto.PayloadEncryptionFilter;
import com.zepto.common.web.ApiResponse;
import com.zepto.common.web.ProblemDetailFactory;
import com.zepto.notification.NotificationProperties;
import com.zepto.notification.channel.EmailSender;
import com.zepto.notification.channel.SmsSender;
import com.zepto.notification.service.impl.NotificationServiceImpl;
import com.zepto.notification.template.EmailTemplate;
import com.zepto.notification.template.EmailTemplateRenderer;
import com.zepto.notification.template.RenderedEmail;
import com.zepto.order.event.OrderPlacedEvent;
import com.zepto.payment.event.PaymentSucceededEvent;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fast automated sanity suite verifying core platform contracts: AES-256-GCM payload encryption,
 * HTTP filter round-trip &amp; webhook bypass, branded HTML email templates, and notification
 * dispatch for forgot password, order confirmation, and payment success.
 */
@Tag("sanity")
class ApplicationSanityTest {

  private static final String DEV_KEY =
      Base64.getEncoder()
          .encodeToString("zepto-dev-aes-256-gcm-key-32byte".getBytes(StandardCharsets.UTF_8));

  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  @Test
  void aesGcmEncryptsDecryptsAndRejectsTampering() {
    AesGcmCryptoService crypto = new AesGcmCryptoService(new EncryptionProperties(true, DEV_KEY));
    String plaintext = "{\"orderNumber\":\"ZPT-1001\",\"amount\":\"₹499.00\"}";

    String first = crypto.encrypt(plaintext);
    String second = crypto.encrypt(plaintext);

    assertThat(first).isNotEqualTo(second);
    assertThat(crypto.decrypt(first)).isEqualTo(plaintext);
    assertThat(crypto.decrypt(second)).isEqualTo(plaintext);

    byte[] raw = Base64.getDecoder().decode(first);
    raw[raw.length - 1] ^= 0x01;
    String tampered = Base64.getEncoder().encodeToString(raw);
    assertThatThrownBy(() -> crypto.decrypt(tampered))
        .isInstanceOf(PayloadEncryptionException.class);
    assertThatThrownBy(() -> crypto.decrypt("not-valid-base64!!!"))
        .isInstanceOf(PayloadEncryptionException.class);
    assertThatThrownBy(() -> new AesGcmCryptoService(new EncryptionProperties(true, "c2hvcnQ=")))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void encryptionFilterRoundTripsApiRequestsAndBypassesWebhook() throws Exception {
    AesGcmCryptoService crypto = new AesGcmCryptoService(new EncryptionProperties(true, DEV_KEY));
    ProblemDetailFactory problems = new ProblemDetailFactory(Clock.systemUTC());
    PayloadEncryptionFilter filter = new PayloadEncryptionFilter(crypto, objectMapper, problems);

    MockMvc mockMvc =
        MockMvcBuilders.standaloneSetup(new SanityEchoController()).addFilter(filter).build();

    String plainReq = objectMapper.writeValueAsString(Map.of("email", "asha@zepto.local"));
    String encryptedReq =
        objectMapper.writeValueAsString(new EncryptedPayload(crypto.encrypt(plainReq)));

    MvcResult result =
        mockMvc
            .perform(
                post("/api/v1/sanity/echo")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(encryptedReq))
            .andExpect(status().isOk())
            .andExpect(header().string(PayloadEncryptionFilter.ENCRYPTED_HEADER, "true"))
            .andReturn();

    EncryptedPayload encryptedResp =
        objectMapper.readValue(result.getResponse().getContentAsString(), EncryptedPayload.class);
    JsonNode decrypted = objectMapper.readTree(crypto.decrypt(encryptedResp.payload()));
    assertThat(decrypted.path("success").asBoolean()).isTrue();
    assertThat(decrypted.path("message").asText()).isEqualTo("Sanity echo successful");
    assertThat(decrypted.path("data").path("email").asText()).isEqualTo("asha@zepto.local");

    // Unencrypted request body to /api/v1/** must be rejected with encrypted 400 ProblemDetail
    MvcResult badResult =
        mockMvc
            .perform(
                post("/api/v1/sanity/echo")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(plainReq))
            .andExpect(status().isBadRequest())
            .andExpect(header().string(PayloadEncryptionFilter.ENCRYPTED_HEADER, "true"))
            .andReturn();
    EncryptedPayload badEnvelope =
        objectMapper.readValue(
            badResult.getResponse().getContentAsString(), EncryptedPayload.class);
    JsonNode problemNode = objectMapper.readTree(crypto.decrypt(badEnvelope.payload()));
    assertThat(problemNode.path("status").asInt()).isEqualTo(400);
    assertThat(problemNode.path("properties").path("errorCode").asText())
        .isEqualTo("MALFORMED_REQUEST");

    // External Razorpay webhook must bypass payload encryption
    mockMvc
        .perform(
            post("/api/v1/payments/webhook")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"event\":\"payment.captured\"}"))
        .andExpect(status().isOk())
        .andExpect(header().doesNotExist(PayloadEncryptionFilter.ENCRYPTED_HEADER));
  }

  @Test
  void allBrandedHtmlAndTextEmailTemplatesRenderWithoutMissingPlaceholders() {
    EmailTemplateRenderer renderer = new EmailTemplateRenderer();
    Map<String, String> values =
        Map.ofEntries(
            Map.entry("firstName", "Asha <script>alert(1)</script>"),
            Map.entry("otp", "482910"),
            Map.entry("validMinutes", "15"),
            Map.entry("orderNumber", "ZPT-20261215-001"),
            Map.entry("totalAmount", "649.50"),
            Map.entry("amount", "649.50"),
            Map.entry("paymentId", "pay_Sanity123"),
            Map.entry("paymentMethod", "UPI"),
            Map.entry("paidAt", "15 Dec 2026, 15:00 UTC"),
            Map.entry("status", "out for delivery"),
            Map.entry("shopName", "Fresh Mart"),
            Map.entry("reason", "Verified"),
            Map.entry("supportAddress", "support@zepto.local"));

    for (EmailTemplate template : EmailTemplate.values()) {
      RenderedEmail rendered = renderer.render(template, values);
      assertThat(rendered.subject())
          .as("subject for " + template)
          .isNotBlank()
          .doesNotContain("{{");
      assertThat(rendered.body()).as("text body for " + template).isNotBlank().doesNotContain("{{");
      assertThat(rendered.htmlBody())
          .as("html body for " + template)
          .contains("<!DOCTYPE html>")
          .contains("zepto")
          .contains("support@zepto.local")
          .doesNotContain("{{")
          .doesNotContain("<script>");
    }

    RenderedEmail otpMail = renderer.render(EmailTemplate.PASSWORD_RESET_OTP, values);
    assertThat(otpMail.htmlBody()).contains("482910").contains("&lt;script&gt;");

    RenderedEmail orderMail = renderer.render(EmailTemplate.ORDER_PLACED, values);
    assertThat(orderMail.htmlBody()).contains("ZPT-20261215-001").contains("649.50");

    RenderedEmail paymentMail = renderer.render(EmailTemplate.PAYMENT_SUCCESSFUL, values);
    assertThat(paymentMail.htmlBody()).contains("pay_Sanity123").contains("UPI").contains("649.50");
  }

  @Test
  void notificationServiceSendsHtmlMailsForOtpOrderAndPayment() {
    EmailSender emailSender = mock(EmailSender.class);
    SmsSender smsSender = mock(SmsSender.class);
    EmailTemplateRenderer renderer = new EmailTemplateRenderer();
    NotificationProperties props =
        new NotificationProperties(true, false, "no-reply@zepto.local", "support@zepto.local");
    NotificationServiceImpl service =
        new NotificationServiceImpl(emailSender, smsSender, renderer, props);

    service.passwordResetOtp(new PasswordResetOtpEvent("asha@zepto.local", "Asha", "654321", 15));
    service.orderPlaced(
        new OrderPlacedEvent(
            1L, "ZPT-9001", 2L, "asha@zepto.local", "9876543210", new BigDecimal("299.00")));
    service.paymentSucceeded(
        new PaymentSucceededEvent(
            10L,
            1L,
            "ZPT-9001",
            "asha@zepto.local",
            new BigDecimal("299.00"),
            "pay_9001",
            "UPI",
            Instant.parse("2026-12-15T15:00:00Z")));

    ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);
    verify(emailSender)
        .sendHtml(
            eq("asha@zepto.local"),
            eq("Your Zepto password reset code"),
            anyString(),
            htmlCaptor.capture());
    assertThat(htmlCaptor.getValue()).contains("654321");

    verify(emailSender)
        .sendHtml(
            eq("asha@zepto.local"),
            eq("Your Zepto order ZPT-9001 is placed"),
            anyString(),
            anyString());

    verify(emailSender)
        .sendHtml(
            eq("asha@zepto.local"),
            eq("Payment successful for Zepto order ZPT-9001"),
            anyString(),
            anyString());
  }

  /** Minimal controller used by the standalone MockMvc encryption filter sanity test. */
  @RestController
  static class SanityEchoController {

    /**
     * Echoes the request body wrapped in {@link ApiResponse}.
     *
     * @param body request map
     * @return wrapped response
     */
    @PostMapping("/api/v1/sanity/echo")
    ResponseEntity<ApiResponse<Map<String, Object>>> echo(@RequestBody Map<String, Object> body) {
      return ResponseEntity.ok(ApiResponse.ok("Sanity echo successful", body));
    }

    /**
     * Simulates the unencrypted Razorpay webhook endpoint.
     *
     * @param raw raw JSON string
     * @return plain OK response
     */
    @PostMapping("/api/v1/payments/webhook")
    ResponseEntity<String> webhook(@RequestBody String raw) {
      return ResponseEntity.ok(raw);
    }
  }
}

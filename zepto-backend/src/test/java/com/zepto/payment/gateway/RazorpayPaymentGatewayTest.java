package com.zepto.payment.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.razorpay.OrderClient;
import com.razorpay.PaymentClient;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.PaymentException;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** Unit tests for {@link RazorpayPaymentGateway} signature checks and error mapping. */
class RazorpayPaymentGatewayTest {

  private static final RazorpayProperties PROPS =
      new RazorpayProperties("rzp_test_key", "key-secret", "hook-secret");

  private final RazorpayClient client = mock(RazorpayClient.class);
  private final OrderClient orders = mock(OrderClient.class);
  private final PaymentClient payments = mock(PaymentClient.class);
  private RazorpayPaymentGateway gateway;

  @BeforeEach
  void setUp() {
    ReflectionTestUtils.setField(client, "orders", orders);
    ReflectionTestUtils.setField(client, "payments", payments);
    gateway = new RazorpayPaymentGateway(client, PROPS);
  }

  @Test
  void createsOrdersInPaise() throws Exception {
    given(orders.create(any(JSONObject.class)))
        .willReturn(new com.razorpay.Order(new JSONObject().put("id", "order_1")));
    assertThat(gateway.createOrder("ZPT-1", 12_345, "INR")).isEqualTo("order_1");
  }

  @Test
  void wrapsGatewayErrorsForRetryAndRecoversWithPaymentException() throws Exception {
    given(orders.create(any(JSONObject.class))).willThrow(new RazorpayException("down"));
    assertThatThrownBy(() -> gateway.createOrder("ZPT-1", 100, "INR"))
        .isInstanceOf(RazorpayPaymentGateway.RazorpayExceptionWrapper.class)
        .hasMessage("down");

    var wrapper = new RazorpayPaymentGateway.RazorpayExceptionWrapper(new RazorpayException("x"));
    assertThatThrownBy(() -> gateway.recoverCreateOrder(wrapper, "r", 1, "INR"))
        .isInstanceOf(PaymentException.class)
        .extracting(e -> ((PaymentException) e).getErrorCode())
        .isEqualTo(ErrorCode.PAYMENT_GATEWAY_ERROR);
    assertThatThrownBy(() -> gateway.recoverRefund(wrapper, "pay", 1))
        .isInstanceOf(PaymentException.class);
  }

  @Test
  void requestsRefunds() throws Exception {
    given(payments.refund(eq("pay_1"), any(JSONObject.class)))
        .willReturn(new com.razorpay.Refund(new JSONObject().put("id", "rfnd_1")));
    assertThat(gateway.refund("pay_1", 500)).isEqualTo("rfnd_1");

    given(payments.refund(eq("pay_2"), any(JSONObject.class)))
        .willThrow(new RazorpayException("no"));
    assertThatThrownBy(() -> gateway.refund("pay_2", 500))
        .isInstanceOf(RazorpayPaymentGateway.RazorpayExceptionWrapper.class);
  }

  @Test
  void verifiesSignaturesWithTheRightSecrets() {
    String paymentSig = SignatureVerifier.hmacSha256Hex("order_1|pay_1", "key-secret");
    assertThat(gateway.isPaymentSignatureValid("order_1", "pay_1", paymentSig)).isTrue();
    assertThat(gateway.isPaymentSignatureValid("order_1", "pay_2", paymentSig)).isFalse();

    String hookSig = SignatureVerifier.hmacSha256Hex("{}", "hook-secret");
    assertThat(gateway.isWebhookSignatureValid("{}", hookSig)).isTrue();
    assertThat(gateway.isWebhookSignatureValid("{}", paymentSig)).isFalse();
    assertThat(gateway.publicKeyId()).isEqualTo("rzp_test_key");
    assertThat(PROPS.toString()).doesNotContain("key-secret").doesNotContain("hook-secret");
  }

  @Test
  void signatureVerifierIsCaseInsensitiveAndNullSafe() {
    String sig = SignatureVerifier.hmacSha256Hex("data", "secret");
    // Known HMAC-SHA256 test vector shape: 64 lower-case hex characters.
    assertThat(sig).hasSize(64).matches("[0-9a-f]+");
    assertThat(SignatureVerifier.matches("data", " " + sig.toUpperCase() + " ", "secret")).isTrue();
    assertThat(SignatureVerifier.matches(null, sig, "secret")).isFalse();
    assertThat(SignatureVerifier.matches("data", null, "secret")).isFalse();
    assertThat(SignatureVerifier.matches("data", sig, null)).isFalse();
    assertThat(SignatureVerifier.matches("data", "short", "secret")).isFalse();
  }

  @Test
  void clientConfigBuildsAClient() throws Exception {
    assertThat(new RazorpayClientConfig().razorpayClient(PROPS)).isNotNull();
  }
}

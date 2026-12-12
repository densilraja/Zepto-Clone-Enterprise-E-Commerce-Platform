package com.zepto.payment.gateway;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Creates the Razorpay SDK client from validated properties. */
@Configuration
public class RazorpayClientConfig {

  /**
   * Builds the client.
   *
   * @param properties Razorpay credentials
   * @return the client
   * @throws RazorpayException if the SDK rejects the credentials format
   */
  @Bean
  public RazorpayClient razorpayClient(RazorpayProperties properties) throws RazorpayException {
    return new RazorpayClient(properties.keyId(), properties.keySecret());
  }
}

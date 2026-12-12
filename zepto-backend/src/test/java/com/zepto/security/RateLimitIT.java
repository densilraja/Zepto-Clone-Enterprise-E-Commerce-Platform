package com.zepto.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

/** Login attempts are limited per client address. */
@TestPropertySource(properties = "app.rate-limit.enabled=true")
class RateLimitIT extends IntegrationTest {

  private static final String BODY = "{\"email\":\"a@example.com\",\"password\":\"Wrong@1234\"}";

  @Test
  void sixthLoginInAMinuteIsRejected() throws Exception {
    for (int i = 0; i < 5; i++) {
      mvc.perform(
              post("/api/v1/auth/login")
                  .with(
                      r -> {
                        r.setRemoteAddr("203.0.113.7");
                        return r;
                      })
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(BODY))
          .andExpect(status().isUnauthorized())
          .andExpect(header().exists("X-RateLimit-Remaining"));
    }
    mvc.perform(
            post("/api/v1/auth/login")
                .with(
                    r -> {
                      r.setRemoteAddr("203.0.113.7");
                      return r;
                    })
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY))
        .andExpect(status().isTooManyRequests())
        .andExpect(header().exists("Retry-After"))
        .andExpect(jsonPath("$.errorCode").value("RATE_LIMITED"));
    mvc.perform(
            post("/api/v1/auth/login")
                .with(
                    r -> {
                      r.setRemoteAddr("198.51.100.9");
                      return r;
                    })
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY))
        .andExpect(status().isUnauthorized());
  }
}

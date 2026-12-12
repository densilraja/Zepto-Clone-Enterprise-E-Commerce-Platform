package com.zepto.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.support.IntegrationTest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** The role matrix of docs/SECURITY_MODEL.md, token handling, headers and CORS. */
class SecurityIT extends IntegrationTest {

  static Stream<Arguments> roleMatrix() {
    return Stream.of(
        Arguments.of("GET", "/api/v1/admin/users", UserRole.USER, 403),
        Arguments.of("GET", "/api/v1/admin/users", UserRole.VENDOR, 403),
        Arguments.of("GET", "/api/v1/admin/users", UserRole.ADMIN, 200),
        Arguments.of("GET", "/api/v1/manage/products", UserRole.USER, 403),
        Arguments.of("GET", "/api/v1/manage/products", UserRole.DELIVERY_PARTNER, 403),
        Arguments.of("GET", "/api/v1/manage/products", UserRole.ADMIN, 200),
        Arguments.of("GET", "/api/v1/cart", UserRole.VENDOR, 403),
        Arguments.of("GET", "/api/v1/cart", UserRole.ADMIN, 403),
        Arguments.of("GET", "/api/v1/cart", UserRole.USER, 200),
        Arguments.of("GET", "/api/v1/orders", UserRole.DELIVERY_PARTNER, 403),
        Arguments.of("GET", "/api/v1/deliveries/me", UserRole.USER, 403),
        Arguments.of("GET", "/api/v1/vendors/me/analytics/overview", UserRole.USER, 403),
        Arguments.of("GET", "/api/v1/admin/analytics/overview", UserRole.VENDOR, 403),
        Arguments.of("GET", "/actuator/info", UserRole.USER, 200),
        Arguments.of("GET", "/actuator/metrics", UserRole.USER, 403),
        Arguments.of("GET", "/actuator/metrics", UserRole.ADMIN, 200),
        Arguments.of("GET", "/v3/api-docs", UserRole.USER, 403),
        Arguments.of("GET", "/v3/api-docs", UserRole.ADMIN, 200));
  }

  @ParameterizedTest(name = "{0} {1} as {2} -> {3}")
  @MethodSource("roleMatrix")
  void rolesAreEnforced(String method, String path, UserRole role, int expected) throws Exception {
    User user = data.user(role);
    mvc.perform(
            MockMvcRequestBuilders.request(HttpMethod.valueOf(method), path)
                .header("Authorization", data.bearer(user)))
        .andExpect(status().is(expected));
  }

  @Test
  void anonymousCallersGetAProblemWith401() throws Exception {
    mvc.perform(get("/api/v1/orders"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().exists("WWW-Authenticate"))
        .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.type").value("https://zepto.example.com/problems/unauthorized"));
  }

  @Test
  void tamperedOrForeignTokensAreRejected() throws Exception {
    User user = data.user(UserRole.USER);
    String token = data.bearer(user);
    mvc.perform(get("/api/v1/cart").header("Authorization", token + "x"))
        .andExpect(status().isUnauthorized());
    mvc.perform(get("/api/v1/cart").header("Authorization", "Basic abc"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void publicCatalogueNeedsNoToken() throws Exception {
    mvc.perform(get("/api/v1/products")).andExpect(status().isOk());
    mvc.perform(get("/api/v1/categories")).andExpect(status().isOk());
    mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
  }

  @Test
  void responsesCarrySecurityHeadersAndTraceId() throws Exception {
    mvc.perform(get("/api/v1/products").header("X-Request-Id", "trace-123"))
        .andExpect(header().string("X-Request-Id", "trace-123"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("X-Frame-Options", "DENY"))
        .andExpect(header().exists("Content-Security-Policy"))
        .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    mvc.perform(get("/api/v1/products").header("X-Request-Id", "bad id with spaces"))
        .andExpect(
            header().string("X-Request-Id", org.hamcrest.Matchers.not("bad id with spaces")));
  }

  @Test
  void corsAllowsOnlyConfiguredOrigins() throws Exception {
    mvc.perform(
            options("/api/v1/products")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
        .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    mvc.perform(
            options("/api/v1/products")
                .header("Origin", "https://evil.example.com")
                .header("Access-Control-Request-Method", "GET"))
        .andExpect(status().isForbidden());
  }

  @Test
  void unknownPathsAndMethodsGiveProblems() throws Exception {
    User user = data.user(UserRole.USER);
    mvc.perform(get("/api/v1/nope").header("Authorization", data.bearer(user)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));
    mvc.perform(post("/api/v1/products").header("Authorization", data.bearer(user)))
        .andExpect(status().isMethodNotAllowed());
    mvc.perform(get("/api/v1/products?minPrice=abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("TYPE_MISMATCH"));
  }
}

package com.zepto.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.auth.dto.LoginRequest;
import com.zepto.auth.dto.RegisterRequest;
import com.zepto.support.IntegrationTest;
import com.zepto.support.TestDataFactory;
import com.zepto.user.dto.ChangePasswordRequest;
import com.zepto.user.dto.UpdateProfileRequest;
import com.zepto.user.dto.UserStatusRequest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.dto.VendorRegisterRequest;
import com.zepto.vendor.entity.BusinessType;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** Registration, login, token refresh and rotation, lockout, logout and profile changes. */
class AuthFlowIT extends IntegrationTest {

  private static final String COOKIE = "zepto_refresh";

  @Test
  void registerLoginRefreshAndLogout() throws Exception {
    RegisterRequest register =
        new RegisterRequest("Asha", "Rao", "Asha@Example.com", "9876501234", "Secret@123");
    MvcResult registered =
        call(post("/api/v1/auth/register"), null, register)
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/v1/users/me"))
            .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.data.expiresIn").value(900))
            .andExpect(jsonPath("$.data.user.email").value("asha@example.com"))
            .andExpect(jsonPath("$.data.user.role").value("USER"))
            .andExpect(cookie().httpOnly(COOKIE, true))
            .andReturn();
    assertThat(registered.getResponse().getHeader("Set-Cookie")).contains("SameSite=Strict");

    call(post("/api/v1/auth/register"), null, register)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("RESOURCE_ALREADY_EXISTS"));

    MvcResult login =
        call(post("/api/v1/auth/login"), null, new LoginRequest("asha@example.com", "Secret@123"))
            .andExpect(status().isOk())
            .andReturn();
    Cookie first = login.getResponse().getCookie(COOKIE);

    MvcResult refreshed =
        mvc.perform(post("/api/v1/auth/refresh").cookie(first))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
            .andReturn();
    Cookie second = refreshed.getResponse().getCookie(COOKIE);
    assertThat(second.getValue()).isNotEqualTo(first.getValue());

    // Replaying a rotated token is treated as theft: the whole family is revoked.
    mvc.perform(post("/api/v1/auth/refresh").cookie(first))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("INVALID_REFRESH_TOKEN"));
    mvc.perform(post("/api/v1/auth/refresh").cookie(second)).andExpect(status().isUnauthorized());

    MvcResult again =
        call(post("/api/v1/auth/login"), null, new LoginRequest("asha@example.com", "Secret@123"))
            .andReturn();
    Cookie third = again.getResponse().getCookie(COOKIE);
    mvc.perform(post("/api/v1/auth/logout").cookie(third))
        .andExpect(status().isOk())
        .andExpect(cookie().maxAge(COOKIE, 0));
    mvc.perform(post("/api/v1/auth/refresh").cookie(third)).andExpect(status().isUnauthorized());
    mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
  }

  @Test
  void wrongPasswordsLockTheAccount() throws Exception {
    User user = data.user(UserRole.USER);
    LoginRequest wrong = new LoginRequest(user.getEmail(), "Wrong@1234");
    for (int i = 0; i < 5; i++) {
      call(post("/api/v1/auth/login"), null, wrong)
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));
    }
    call(
            post("/api/v1/auth/login"),
            null,
            new LoginRequest(user.getEmail(), TestDataFactory.PASSWORD))
        .andExpect(status().isLocked())
        .andExpect(jsonPath("$.errorCode").value("ACCOUNT_LOCKED"));
  }

  @Test
  void unknownEmailGetsTheSameAnswerAsAWrongPassword() throws Exception {
    call(post("/api/v1/auth/login"), null, new LoginRequest("nobody@example.com", "Wrong@1234"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"))
        .andExpect(jsonPath("$.detail").value("Invalid email or password"));
  }

  @Test
  void invalidRegistrationIsRejectedWithFieldErrors() throws Exception {
    call(
            post("/api/v1/auth/register"),
            null,
            new RegisterRequest("", "Rao", "not-an-email", "123", "weak"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors.length()").value(4))
        .andExpect(jsonPath("$.traceId").isNotEmpty());
    mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));
  }

  @Test
  void usersManageTheirProfileAndPassword() throws Exception {
    User user = data.user(UserRole.USER);
    call(get("/api/v1/users/me"), user, null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.email").value(user.getEmail()));
    call(put("/api/v1/users/me"), user, new UpdateProfileRequest("New", "Name", "9811112222"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.firstName").value("New"));

    call(
            put("/api/v1/users/me/password"),
            user,
            new ChangePasswordRequest("Wrong@1234", "Better@5678"))
        .andExpect(status().isUnauthorized());
    call(
            put("/api/v1/users/me/password"),
            user,
            new ChangePasswordRequest(TestDataFactory.PASSWORD, "Better@5678"))
        .andExpect(status().isOk());
    call(post("/api/v1/auth/login"), null, new LoginRequest(user.getEmail(), "Better@5678"))
        .andExpect(status().isOk());
  }

  @Test
  void disabledUsersCannotLogIn() throws Exception {
    User admin = data.user(UserRole.ADMIN);
    User user = data.user(UserRole.USER);
    call(get("/api/v1/admin/users?role=USER"), admin, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));
    call(get("/api/v1/admin/users/" + user.getId()), admin, null)
        .andExpect(jsonPath("$.data.id").value(user.getId()));
    call(
            put("/api/v1/admin/users/" + user.getId() + "/status"),
            admin,
            new UserStatusRequest(false))
        .andExpect(jsonPath("$.data.enabled").value(false));
    call(
            post("/api/v1/auth/login"),
            null,
            new LoginRequest(user.getEmail(), TestDataFactory.PASSWORD))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("ACCOUNT_DISABLED"));
    call(
            put("/api/v1/admin/users/" + admin.getId() + "/status"),
            admin,
            new UserStatusRequest(false))
        .andExpect(status().isUnprocessableEntity());
  }

  @Test
  void vendorsCanLogInOnlyAfterApproval() throws Exception {
    User admin = data.user(UserRole.ADMIN);
    VendorRegisterRequest request =
        new VendorRegisterRequest(
            "Ravi",
            "Shah",
            "shop@example.com",
            "9822223333",
            "Vendor@123",
            "Fresh Mart",
            "27AAPFU0939F1ZV",
            "AAPFU0939F",
            BusinessType.GROCERY);
    long vendorId =
        idFrom(
            call(post("/api/v1/vendors/register"), null, request)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING")),
            "/id");
    call(post("/api/v1/vendors/register"), null, request).andExpect(status().isConflict());

    LoginRequest login = new LoginRequest("shop@example.com", "Vendor@123");
    call(post("/api/v1/auth/login"), null, login)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("VENDOR_NOT_APPROVED"));

    call(post("/api/v1/admin/vendors/" + vendorId + "/approve"), admin, null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("APPROVED"));
    String token =
        json.readTree(
                call(post("/api/v1/auth/login"), null, login)
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString())
            .path("data")
            .get("accessToken")
            .asText();
    mvc.perform(get("/api/v1/vendors/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.shopName").value("Fresh Mart"));
  }
}

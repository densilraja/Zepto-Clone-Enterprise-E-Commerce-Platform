package com.zepto.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.auth.service.AuthProperties;
import com.zepto.auth.service.AuthResult;
import com.zepto.auth.service.AuthService;
import com.zepto.auth.service.PasswordResetService;
import com.zepto.common.exception.InvalidTokenException;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slice of {@link AuthController}. */
@ControllerTest(AuthController.class)
@Import(RefreshCookieFactory.class)
@EnableConfigurationProperties(AuthProperties.class)
class AuthControllerTest {

  private static final String REGISTER =
      "{\"firstName\":\"Asha\",\"lastName\":\"Rao\",\"email\":\"a@example.com\",\"phone\":\"9876543210\","
          + "\"password\":\"Secret@123\"}";

  @Autowired private MockMvc mvc;
  @MockitoBean private AuthService service;
  @MockitoBean private PasswordResetService passwordResetService;

  @Test
  void registerAndLoginSetTheRefreshCookie() throws Exception {
    AuthResult result = new AuthResult(Fixtures.auth(), "refresh-1");
    given(service.register(any())).willReturn(result);
    given(service.login(any())).willReturn(result);

    mvc.perform(
            post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(REGISTER))
        .andExpect(status().isCreated())
        .andExpect(cookie().value("zepto_refresh", "refresh-1"))
        .andExpect(cookie().httpOnly("zepto_refresh", true))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.accessToken").value("access.jwt"));
    mvc.perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@example.com\",\"password\":\"x\"}"))
        .andExpect(status().isOk())
        .andExpect(cookie().path("zepto_refresh", "/api/v1/auth"))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.accessToken").value("access.jwt"));
  }

  @Test
  void refreshRotatesAndLogoutClears() throws Exception {
    given(service.refresh("old")).willReturn(new AuthResult(Fixtures.auth(), "new"));
    mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("zepto_refresh", "old")))
        .andExpect(status().isOk())
        .andExpect(cookie().value("zepto_refresh", "new"))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.accessToken").value("access.jwt"));
    given(service.refresh(null)).willThrow(new InvalidTokenException("Refresh token is missing"));
    mvc.perform(post("/api/v1/auth/refresh"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("INVALID_REFRESH_TOKEN"));
    mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("zepto_refresh", "old")))
        .andExpect(status().isOk())
        .andExpect(cookie().maxAge("zepto_refresh", 0))
        .andExpect(jsonPath("$.success").value(true));
    verify(service).logout("old");
    mvc.perform(post("/api/v1/auth/logout"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
  }

  @Test
  void forgotAndResetPasswordAcceptValidRequests() throws Exception {
    mvc.perform(
            post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@example.com\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    verify(passwordResetService).requestOtp("a@example.com");

    mvc.perform(
            post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"email\":\"a@example.com\",\"otp\":\"123456\","
                        + "\"newPassword\":\"NewSecret@123\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    verify(passwordResetService).resetPassword(any());
  }

  @Test
  void validatesInput() throws Exception {
    mvc.perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"bad\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors").isArray());
  }
}

package com.zepto.user.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.support.Principals;
import com.zepto.user.entity.UserRole;
import com.zepto.user.service.UserService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slices of {@link UserController} and {@link AdminUserController}. */
@ControllerTest({UserController.class, AdminUserController.class})
class UserControllersTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private UserService service;

  @Test
  void profileEndpoints() throws Exception {
    given(service.getProfile(Principals.ID)).willReturn(Fixtures.user());
    given(service.updateProfile(eq(Principals.ID), any())).willReturn(Fixtures.user());
    mvc.perform(get("/api/v1/users/me").with(as(UserRole.VENDOR)))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.email").value("asha@example.com"));
    mvc.perform(
            put("/api/v1/users/me")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"A\",\"lastName\":\"B\",\"phone\":\"9876543210\"}"))
        .andExpect(status().isOk());
    mvc.perform(
            put("/api/v1/users/me/password")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"Old@12345\",\"newPassword\":\"New@12345\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            put("/api/v1/users/me/password")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"Old@12345\",\"newPassword\":\"weak\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].rejectedValue").doesNotExist());
  }

  @Test
  void adminEndpoints() throws Exception {
    given(service.search(eq(UserRole.USER), eq("asha"), any()))
        .willReturn(Fixtures.page(List.of(Fixtures.user())));
    given(service.getById(1L)).willReturn(Fixtures.user());
    given(service.setEnabled(Principals.ID, 1L, false)).willReturn(Fixtures.user());
    mvc.perform(get("/api/v1/admin/users?role=USER&q=asha").with(as(UserRole.ADMIN)))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.content[0].id").value(1));
    mvc.perform(get("/api/v1/admin/users/1").with(as(UserRole.ADMIN))).andExpect(status().isOk());
    mvc.perform(
            put("/api/v1/admin/users/1/status")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"enabled\":false}"))
        .andExpect(status().isOk());
    mvc.perform(get("/api/v1/admin/users?role=GOD").with(as(UserRole.ADMIN)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("TYPE_MISMATCH"));
    mvc.perform(get("/api/v1/admin/users").with(as(UserRole.USER)))
        .andExpect(status().isForbidden());
  }
}

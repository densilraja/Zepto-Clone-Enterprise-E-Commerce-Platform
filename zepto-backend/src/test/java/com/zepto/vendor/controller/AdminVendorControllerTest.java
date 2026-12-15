package com.zepto.vendor.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.support.Principals;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.service.AdminVendorService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slice of {@link AdminVendorController}. */
@ControllerTest(AdminVendorController.class)
class AdminVendorControllerTest {

  private static final String REASON = "{\"reason\":\"Documents unreadable\"}";

  @Autowired private MockMvc mvc;
  @MockitoBean private AdminVendorService service;

  @Test
  void decisions() throws Exception {
    given(service.list(eq(VendorStatus.PENDING), any()))
        .willReturn(Fixtures.page(List.of(Fixtures.vendor())));
    given(service.get(14L)).willReturn(Fixtures.vendor());
    given(service.approve(Principals.ID, 14L)).willReturn(Fixtures.vendor());
    given(service.reject(Principals.ID, 14L, "Documents unreadable")).willReturn(Fixtures.vendor());
    given(service.suspend(Principals.ID, 14L, "Documents unreadable"))
        .willReturn(Fixtures.vendor());

    mvc.perform(get("/api/v1/admin/vendors?status=PENDING").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk());
    mvc.perform(get("/api/v1/admin/vendors/14").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk());
    mvc.perform(post("/api/v1/admin/vendors/14/approve").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk());
    mvc.perform(
            post("/api/v1/admin/vendors/14/reject")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(REASON))
        .andExpect(status().isOk());
    mvc.perform(
            post("/api/v1/admin/vendors/14/suspend")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(REASON))
        .andExpect(status().isOk());
    mvc.perform(
            post("/api/v1/admin/vendors/14/reject")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest());
    mvc.perform(delete("/api/v1/admin/vendors/14").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    verify(service).delete(Principals.ID, 14L);
    mvc.perform(post("/api/v1/admin/vendors/14/approve").with(as(UserRole.VENDOR)))
        .andExpect(status().isForbidden());
  }
}

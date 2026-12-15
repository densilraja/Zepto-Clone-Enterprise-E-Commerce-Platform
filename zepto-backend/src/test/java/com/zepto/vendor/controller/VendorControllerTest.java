package com.zepto.vendor.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.support.Principals;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.service.VendorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slice of {@link VendorController}. */
@ControllerTest(VendorController.class)
class VendorControllerTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private VendorService service;

  @Test
  void registerAndProfile() throws Exception {
    given(service.register(any())).willReturn(Fixtures.vendor());
    given(service.getMine(Principals.ID)).willReturn(Fixtures.vendor());
    mvc.perform(
            post("/api/v1/vendors/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"firstName\":\"R\",\"lastName\":\"S\",\"email\":\"s@example.com\",\"phone\":\"9822223333\","
                        + "\"password\":\"Vendor@123\",\"shopName\":\"Fresh Mart\",\"gstNumber\":\"27AAPFU0939F1ZV\","
                        + "\"businessType\":\"GROCERY\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/vendors/me"));
    mvc.perform(
            post("/api/v1/vendors/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"gstNumber\":\"bad\"}"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/vendors/me").with(as(UserRole.VENDOR)))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.shopName").value("Fresh Mart"));
    mvc.perform(get("/api/v1/vendors/me").with(as(UserRole.USER)))
        .andExpect(status().isForbidden());
  }
}

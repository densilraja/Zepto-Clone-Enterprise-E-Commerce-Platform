package com.zepto.address.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.address.service.AddressService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.support.Principals;
import com.zepto.user.entity.UserRole;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slice of {@link AddressController}. */
@ControllerTest(AddressController.class)
class AddressControllerTest {

  private static final String JSON =
      "{\"fullName\":\"Asha\",\"phoneNumber\":\"9876543210\",\"houseNumber\":\"1\",\"street\":\"Main\","
          + "\"city\":\"Pune\",\"state\":\"MH\",\"pincode\":\"411001\",\"addressType\":\"HOME\"}";

  @Autowired private MockMvc mvc;
  @MockitoBean private AddressService service;

  @Test
  void crud() throws Exception {
    given(service.list(Principals.ID)).willReturn(List.of(Fixtures.address()));
    given(service.get(Principals.ID, 3L)).willReturn(Fixtures.address());
    given(service.create(eq(Principals.ID), any())).willReturn(Fixtures.address());
    given(service.update(eq(Principals.ID), eq(3L), any())).willReturn(Fixtures.address());
    given(service.makeDefault(Principals.ID, 3L)).willReturn(Fixtures.address());

    mvc.perform(get("/api/v1/addresses").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data[0].id").value(3));
    mvc.perform(get("/api/v1/addresses/3").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.id").value(3));
    mvc.perform(
            post("/api/v1/addresses")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/addresses/3"))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.id").value(3));
    mvc.perform(
            put("/api/v1/addresses/3")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.id").value(3));
    mvc.perform(put("/api/v1/addresses/3/default").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.id").value(3));
    mvc.perform(delete("/api/v1/addresses/3").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    verify(service).delete(Principals.ID, 3L);
  }

  @Test
  void rejectsInvalidBodiesAndOtherRoles() throws Exception {
    mvc.perform(
            post("/api/v1/addresses")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
    mvc.perform(get("/api/v1/addresses").with(as(UserRole.VENDOR)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/addresses")).andExpect(status().isUnauthorized());
  }
}

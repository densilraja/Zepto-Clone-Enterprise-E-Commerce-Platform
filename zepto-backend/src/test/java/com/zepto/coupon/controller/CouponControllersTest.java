package com.zepto.coupon.controller;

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

import com.zepto.coupon.service.CouponService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.user.entity.UserRole;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slices of {@link CouponController} and {@link AdminCouponController}. */
@ControllerTest({CouponController.class, AdminCouponController.class})
class CouponControllersTest {

  private static final String JSON =
      "{\"code\":\"SAVE10\",\"discountType\":\"FIXED\",\"discountValue\":10,\"minimumOrderAmount\":100,"
          + "\"expiresAt\":\"2099-01-01T00:00:00Z\"}";

  @Autowired private MockMvc mvc;
  @MockitoBean private CouponService service;

  @Test
  void customersListAvailableCoupons() throws Exception {
    given(service.listAvailable()).willReturn(List.of(Fixtures.coupon()));
    mvc.perform(get("/api/v1/coupons").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data[0].code").value("SAVE10"));
  }

  @Test
  void adminManagesCoupons() throws Exception {
    given(service.list(any())).willReturn(Fixtures.page(List.of(Fixtures.coupon())));
    given(service.get(5L)).willReturn(Fixtures.coupon());
    given(service.create(any())).willReturn(Fixtures.coupon());
    given(service.update(eq(5L), any())).willReturn(Fixtures.coupon());

    mvc.perform(get("/api/v1/admin/coupons").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(get("/api/v1/admin/coupons/5").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            post("/api/v1/admin/coupons")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/admin/coupons/5"))
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            put("/api/v1/admin/coupons/5")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(delete("/api/v1/admin/coupons/5").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    verify(service).deactivate(5L);
    mvc.perform(get("/api/v1/admin/coupons").with(as(UserRole.USER)))
        .andExpect(status().isForbidden());
  }
}

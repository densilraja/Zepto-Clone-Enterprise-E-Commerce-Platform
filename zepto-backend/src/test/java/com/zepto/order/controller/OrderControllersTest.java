package com.zepto.order.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.order.entity.OrderStatus;
import com.zepto.order.service.OrderService;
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

/** Web slices of {@link OrderController} and {@link StaffOrderController}. */
@ControllerTest({OrderController.class, StaffOrderController.class})
class OrderControllersTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private OrderService service;

  @Test
  void customerOrders() throws Exception {
    given(service.placeOrder(eq(Principals.ID), any(), eq("key-1"))).willReturn(Fixtures.order());
    given(service.listMine(eq(Principals.ID), any())).willReturn(Fixtures.page(List.of()));
    given(service.getMine(Principals.ID, 9L)).willReturn(Fixtures.order());
    given(service.cancelMine(Principals.ID, 9L, "late")).willReturn(Fixtures.order());
    given(service.cancelMine(Principals.ID, 9L, null)).willReturn(Fixtures.order());

    mvc.perform(
            post("/api/v1/orders")
                .with(as(UserRole.USER))
                .header("Idempotency-Key", "key-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"addressId\":3}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/orders/9"));
    mvc.perform(
            post("/api/v1/orders")
                .with(as(UserRole.USER))
                .header("Idempotency-Key", "k".repeat(101))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"addressId\":3}"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/orders").with(as(UserRole.USER))).andExpect(status().isOk());
    mvc.perform(get("/api/v1/orders/9").with(as(UserRole.USER)))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.orderNumber").value("ZPT-1"));
    mvc.perform(
            post("/api/v1/orders/9/cancel")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"late\"}"))
        .andExpect(status().isOk());
    mvc.perform(post("/api/v1/orders/9/cancel").with(as(UserRole.USER))).andExpect(status().isOk());
  }

  @Test
  void staffOrders() throws Exception {
    given(service.listForStaff(any(), eq(OrderStatus.PACKED), any()))
        .willReturn(Fixtures.page(List.of()));
    given(service.getForStaff(any(), eq(9L))).willReturn(Fixtures.order());
    given(service.updateStatusAsStaff(any(), eq(9L), eq(OrderStatus.CONFIRMED)))
        .willReturn(Fixtures.order());
    mvc.perform(get("/api/v1/manage/orders?status=PACKED").with(as(UserRole.VENDOR)))
        .andExpect(status().isOk());
    mvc.perform(get("/api/v1/manage/orders/9").with(as(UserRole.ADMIN))).andExpect(status().isOk());
    mvc.perform(
            put("/api/v1/manage/orders/9/status")
                .with(as(UserRole.VENDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CONFIRMED\"}"))
        .andExpect(status().isOk());
    mvc.perform(
            put("/api/v1/manage/orders/9/status")
                .with(as(UserRole.VENDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"FLYING\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));
    mvc.perform(get("/api/v1/manage/orders").with(as(UserRole.USER)))
        .andExpect(status().isForbidden());
  }
}

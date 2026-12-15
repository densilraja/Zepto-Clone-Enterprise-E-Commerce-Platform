package com.zepto.delivery.controller;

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

import com.zepto.delivery.service.DeliveryService;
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

/** Web slices of the delivery controllers. */
@ControllerTest({
  AdminDeliveryController.class,
  PartnerDeliveryController.class,
  OrderTrackingController.class
})
class DeliveryControllersTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private DeliveryService service;

  @Test
  void adminEndpoints() throws Exception {
    given(service.createPartner(any())).willReturn(Fixtures.partner());
    given(service.listPartners(eq(true), any()))
        .willReturn(Fixtures.page(List.of(Fixtures.partner())));
    given(service.assign(any())).willReturn(Fixtures.delivery());
    given(service.getByOrder(9L)).willReturn(Fixtures.delivery());
    mvc.perform(
            post("/api/v1/admin/delivery-partners")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"firstName\":\"R\",\"lastName\":\"K\",\"email\":\"r@example.com\",\"phone\":\"9123456780\","
                        + "\"password\":\"Rider@2024x\",\"vehicleNumber\":\"KA01AB1234\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/admin/delivery-partners/6"))
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            post("/api/v1/admin/delivery-partners")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"vehicleNumber\":\"bad\"}"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/admin/delivery-partners?available=true").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            post("/api/v1/admin/deliveries")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderId\":9,\"partnerId\":6}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(get("/api/v1/admin/deliveries/orders/9").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
  }

  @Test
  void partnerAndCustomerEndpoints() throws Exception {
    given(service.listMine(eq(Principals.ID), any()))
        .willReturn(Fixtures.page(List.of(Fixtures.delivery())));
    given(service.updateStatus(eq(Principals.ID), eq(8L), any())).willReturn(Fixtures.delivery());
    given(service.trackMine(Principals.ID, 9L)).willReturn(Fixtures.delivery());
    mvc.perform(get("/api/v1/deliveries/me").with(as(UserRole.DELIVERY_PARTNER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            put("/api/v1/deliveries/me/8/status")
                .with(as(UserRole.DELIVERY_PARTNER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"PICKED_UP\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(get("/api/v1/orders/9/tracking").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.orderNumber").value("ZPT-1"));
    mvc.perform(get("/api/v1/orders/9/tracking").with(as(UserRole.DELIVERY_PARTNER)))
        .andExpect(status().isForbidden());
  }
}

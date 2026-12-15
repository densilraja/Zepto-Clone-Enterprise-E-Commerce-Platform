package com.zepto.inventory.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.inventory.entity.InventoryStatus;
import com.zepto.inventory.service.InventoryService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.user.entity.UserRole;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slice of {@link InventoryController}. */
@ControllerTest(InventoryController.class)
class InventoryControllerTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private InventoryService service;

  @Test
  void listGetUpdate() throws Exception {
    given(service.list(any(), eq(InventoryStatus.LOW_STOCK), any()))
        .willReturn(Fixtures.page(List.of(Fixtures.inventory())));
    given(service.get(any(), eq(11L))).willReturn(Fixtures.inventory());
    given(service.update(any(), eq(11L), any())).willReturn(Fixtures.inventory());
    mvc.perform(get("/api/v1/manage/inventory?status=LOW_STOCK").with(as(UserRole.VENDOR)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(get("/api/v1/manage/inventory/products/11").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.availableQuantity").value(5));
    mvc.perform(
            put("/api/v1/manage/inventory/products/11")
                .with(as(UserRole.VENDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"totalQuantity\":5,\"lowStockThreshold\":2,\"warehouse\":\"MAIN\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            put("/api/v1/manage/inventory/products/11")
                .with(as(UserRole.VENDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"totalQuantity\":-1,\"lowStockThreshold\":2,\"warehouse\":\"MAIN\"}"))
        .andExpect(status().isBadRequest());
  }
}

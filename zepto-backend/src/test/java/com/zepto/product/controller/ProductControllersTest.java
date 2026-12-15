package com.zepto.product.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.product.service.ProductService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.user.entity.UserRole;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slices of {@link ProductController} and {@link ManagedProductController}. */
@ControllerTest({ProductController.class, ManagedProductController.class})
class ProductControllersTest {

  private static final String JSON = "{\"name\":\"Milk\",\"price\":10,\"categoryId\":4}";

  @Autowired private MockMvc mvc;
  @MockitoBean private ProductService service;

  @Test
  void publicSearch() throws Exception {
    given(service.search(any(), any())).willReturn(Fixtures.page(List.of(Fixtures.product())));
    given(service.getVisible(11L)).willReturn(Fixtures.product());
    mvc.perform(get("/api/v1/products?q=milk&categoryId=4&minPrice=1&maxPrice=20&inStock=true"))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.content[0].name").value("Milk"));
    mvc.perform(get("/api/v1/products/11")).andExpect(status().isOk());
    mvc.perform(get("/api/v1/products?minPrice=-1")).andExpect(status().isBadRequest());
  }

  @Test
  void management() throws Exception {
    given(service.searchManaged(any(), any(), any()))
        .willReturn(Fixtures.page(List.of(Fixtures.product())));
    given(service.getManaged(any(), eq(11L))).willReturn(Fixtures.product());
    given(service.create(any(), any())).willReturn(Fixtures.product());
    given(service.update(any(), eq(11L), any())).willReturn(Fixtures.product());

    mvc.perform(get("/api/v1/manage/products?q=milk").with(as(UserRole.VENDOR)))
        .andExpect(status().isOk());
    mvc.perform(get("/api/v1/manage/products/11").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk());
    mvc.perform(
            post("/api/v1/manage/products")
                .with(as(UserRole.VENDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/manage/products/11"));
    mvc.perform(
            put("/api/v1/manage/products/11")
                .with(as(UserRole.VENDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isOk());
    mvc.perform(delete("/api/v1/manage/products/11").with(as(UserRole.VENDOR)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            post("/api/v1/manage/products")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isForbidden());
  }
}

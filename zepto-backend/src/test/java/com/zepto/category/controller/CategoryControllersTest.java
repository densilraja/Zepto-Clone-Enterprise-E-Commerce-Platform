package com.zepto.category.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.category.service.CategoryService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.user.entity.UserRole;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slices of {@link CategoryController} and {@link AdminCategoryController}. */
@ControllerTest({CategoryController.class, AdminCategoryController.class})
class CategoryControllersTest {

  private static final String JSON = "{\"name\":\"Fruits\",\"imageUrl\":\"https://img/x.jpg\"}";

  @Autowired private MockMvc mvc;
  @MockitoBean private CategoryService service;

  @Test
  void publicReads() throws Exception {
    given(service.listVisible()).willReturn(List.of(Fixtures.category()));
    given(service.getVisible(4L)).willReturn(Fixtures.category());
    mvc.perform(get("/api/v1/categories"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data[0].name").value("Fruits"));
    mvc.perform(get("/api/v1/categories/4"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.name").value("Fruits"));
  }

  @Test
  void adminWrites() throws Exception {
    given(service.listAll(any())).willReturn(Fixtures.page(List.of(Fixtures.category())));
    given(service.create(any())).willReturn(Fixtures.category());
    given(service.update(eq(4L), any())).willReturn(Fixtures.category());

    mvc.perform(get("/api/v1/admin/categories").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.totalElements").value(1));
    mvc.perform(
            post("/api/v1/admin/categories")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            put("/api/v1/admin/categories/4")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(delete("/api/v1/admin/categories/4").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    verify(service).delete(4L);

    mvc.perform(
            post("/api/v1/admin/categories")
                .with(as(UserRole.VENDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/v1/admin/categories")
                .with(as(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\",\"imageUrl\":\"javascript:alert(1)\"}"))
        .andExpect(status().isBadRequest());
  }
}

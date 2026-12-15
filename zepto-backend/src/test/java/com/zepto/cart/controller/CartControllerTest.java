package com.zepto.cart.controller;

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

import com.zepto.cart.dto.CartResponse;
import com.zepto.cart.service.CartService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.support.Principals;
import com.zepto.user.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slice of {@link CartController}. */
@ControllerTest(CartController.class)
class CartControllerTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private CartService service;

  @Test
  void delegatesEveryOperation() throws Exception {
    CartResponse cart = Fixtures.cart();
    given(service.getCart(Principals.ID)).willReturn(cart);
    given(service.addItem(eq(Principals.ID), any())).willReturn(cart);
    given(service.updateQuantity(Principals.ID, 5L, 2)).willReturn(cart);
    given(service.removeItem(Principals.ID, 5L)).willReturn(cart);
    given(service.applyCoupon(Principals.ID, "SAVE10")).willReturn(cart);
    given(service.removeCoupon(Principals.ID)).willReturn(cart);

    mvc.perform(get("/api/v1/cart").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.totalItems").value(0));
    mvc.perform(
            post("/api/v1/cart/items")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":5,\"quantity\":1}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            put("/api/v1/cart/items/5")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":2}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(delete("/api/v1/cart/items/5").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(
            post("/api/v1/cart/coupon")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"SAVE10\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(delete("/api/v1/cart/coupon").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(delete("/api/v1/cart").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    verify(service).clear(Principals.ID);
  }

  @Test
  void validatesQuantities() throws Exception {
    mvc.perform(
            post("/api/v1/cart/items")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":5,\"quantity\":0}"))
        .andExpect(status().isBadRequest());
    mvc.perform(
            put("/api/v1/cart/items/5")
                .with(as(UserRole.USER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":51}"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/cart").with(as(UserRole.ADMIN))).andExpect(status().isForbidden());
  }
}

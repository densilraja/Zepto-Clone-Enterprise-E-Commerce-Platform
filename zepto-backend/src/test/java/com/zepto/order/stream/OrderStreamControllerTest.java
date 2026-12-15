package com.zepto.order.stream;

import static com.zepto.support.Principals.as;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.order.service.OrderService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.support.Principals;
import com.zepto.user.entity.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Web slice tests for {@link OrderStreamController}. */
@ControllerTest(OrderStreamController.class)
class OrderStreamControllerTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private OrderService orderService;
  @MockitoBean private OrderEventStreamService streamService;

  @Test
  @DisplayName("GET /api/v1/orders/{orderId}/events opens an SSE stream for USER")
  void streamOrderEventsReturnsSseEmitterForUser() throws Exception {
    SseEmitter emitter = new SseEmitter(1_000L);
    given(orderService.getMine(Principals.ID, 9L)).willReturn(Fixtures.order());
    given(streamService.subscribe(9L, "ZPT-1", "PENDING_PAYMENT")).willReturn(emitter);

    mvc.perform(get("/api/v1/orders/9/events").with(as(UserRole.USER)))
        .andExpect(status().isOk())
        .andExpect(request().asyncStarted());

    verify(orderService).getMine(Principals.ID, 9L);
    verify(streamService).subscribe(9L, "ZPT-1", "PENDING_PAYMENT");
  }

  @Test
  @DisplayName("GET /api/v1/orders/{orderId}/events returns 404 when order is not found")
  void streamOrderEventsReturnsNotFoundWhenOrderMissing() throws Exception {
    given(orderService.getMine(Principals.ID, 99L))
        .willThrow(ResourceNotFoundException.of("Order", 99L));

    mvc.perform(get("/api/v1/orders/99/events").with(as(UserRole.USER)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));

    verifyNoInteractions(streamService);
  }

  @Test
  @DisplayName("GET /api/v1/orders/{orderId}/events returns 403 for non-USER roles")
  void streamOrderEventsReturnsForbiddenForNonUserRoles() throws Exception {
    mvc.perform(get("/api/v1/orders/9/events").with(as(UserRole.ADMIN)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/orders/9/events").with(as(UserRole.VENDOR)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/orders/9/events").with(as(UserRole.DELIVERY_PARTNER)))
        .andExpect(status().isForbidden());

    verifyNoInteractions(orderService, streamService);
  }

  @Test
  @DisplayName("GET /api/v1/orders/{orderId}/events returns 401 when unauthenticated")
  void streamOrderEventsReturnsUnauthorizedWhenAnonymous() throws Exception {
    mvc.perform(get("/api/v1/orders/9/events")).andExpect(status().isUnauthorized());

    verifyNoInteractions(orderService, streamService);
  }
}

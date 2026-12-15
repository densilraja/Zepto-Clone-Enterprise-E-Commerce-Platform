package com.zepto.order.stream;

import com.zepto.order.dto.OrderResponse;
import com.zepto.order.service.OrderService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Server-Sent Events endpoint for live order and delivery updates. */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@PreAuthorize(Roles.USER)
@Tag(name = "Orders", description = "Live order status stream (SSE).")
public class OrderStreamController {

  private final OrderService orderService;
  private final OrderEventStreamService streamService;

  /**
   * Streams live status and payment events for one of the customer's orders.
   *
   * @param user current authenticated customer
   * @param orderId order id
   * @return SSE emitter delivering live updates
   */
  @GetMapping(value = "/{orderId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  @Operation(summary = "Subscribe to live order status updates (SSE)")
  public SseEmitter streamOrderEvents(
      @CurrentUser AuthenticatedUser user, @PathVariable Long orderId) {
    OrderResponse order = orderService.getMine(user.id(), orderId);
    return streamService.subscribe(order.id(), order.orderNumber(), order.status().name());
  }
}

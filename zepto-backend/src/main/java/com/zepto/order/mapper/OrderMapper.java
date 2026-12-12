package com.zepto.order.mapper;

import com.zepto.order.dto.OrderItemResponse;
import com.zepto.order.dto.OrderResponse;
import com.zepto.order.dto.OrderSummaryResponse;
import com.zepto.order.entity.Order;
import com.zepto.order.entity.OrderItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps orders to API responses. */
@Mapper
public interface OrderMapper {

  /**
   * Converts an order with its lines.
   *
   * @param order the order
   * @return the response
   */
  @Mapping(target = "placedAt", source = "createdAt")
  OrderResponse toResponse(Order order);

  /**
   * Converts an order for lists.
   *
   * @param order the order
   * @return the summary
   */
  @Mapping(target = "placedAt", source = "createdAt")
  OrderSummaryResponse toSummary(Order order);

  /**
   * Converts a line.
   *
   * @param item the line
   * @return the response
   */
  @Mapping(target = "productId", source = "product.id")
  OrderItemResponse toItemResponse(OrderItem item);
}

package com.zepto.inventory.mapper;

import com.zepto.inventory.dto.InventoryResponse;
import com.zepto.inventory.entity.Inventory;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps {@link Inventory} entities to API responses. */
@Mapper
public interface InventoryMapper {

  /**
   * Converts an inventory record.
   *
   * @param inventory the record with its product loaded
   * @return the response
   */
  @Mapping(target = "productId", source = "product.id")
  @Mapping(target = "productName", source = "product.name")
  InventoryResponse toResponse(Inventory inventory);
}

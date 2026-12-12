package com.zepto.product.mapper;

import com.zepto.product.dto.ProductImageResponse;
import com.zepto.product.dto.ProductResponse;
import com.zepto.product.entity.Product;
import com.zepto.productimage.entity.ProductImage;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps {@link Product} entities to API responses. */
@Mapper
public interface ProductMapper {

  /**
   * Converts a product, adding the available quantity looked up separately.
   *
   * @param product the product with category, vendor and images loaded
   * @param availableQuantity units available to buy
   * @return the response
   */
  @Mapping(target = "categoryId", source = "product.category.id")
  @Mapping(target = "categoryName", source = "product.category.name")
  @Mapping(target = "vendorId", source = "product.vendor.id")
  @Mapping(target = "vendorName", source = "product.vendor.shopName")
  @Mapping(target = "availableQuantity", source = "availableQuantity")
  @Mapping(target = "inStock", expression = "java(availableQuantity > 0)")
  ProductResponse toResponse(Product product, int availableQuantity);

  /**
   * Converts an image.
   *
   * @param image the image
   * @return the response
   */
  ProductImageResponse toImageResponse(ProductImage image);
}

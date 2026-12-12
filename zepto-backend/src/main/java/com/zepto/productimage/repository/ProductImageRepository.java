package com.zepto.productimage.repository;

import com.zepto.productimage.entity.ProductImage;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for {@link ProductImage}. */
public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {

  /**
   * Counts the images of a product.
   *
   * @param productId product id
   * @return number of images
   */
  long countByProductId(Long productId);

  /**
   * Finds an image of a given product.
   *
   * @param id image id
   * @param productId product id
   * @return the image, if it belongs to the product
   */
  Optional<ProductImage> findByIdAndProductId(Long id, Long productId);
}

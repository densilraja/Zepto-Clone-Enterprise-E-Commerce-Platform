package com.zepto.productimage.service;

import com.zepto.product.dto.ProductImageResponse;
import com.zepto.security.AuthenticatedUser;

/** Uploads and removes product images, enforcing product ownership. */
public interface ProductImageService {

  /**
   * Validates and stores an image and attaches it to a product.
   *
   * @param actor current vendor or administrator
   * @param productId product id
   * @param content raw file bytes
   * @return the stored image
   * @throws com.zepto.common.exception.InvalidFileException if the file is not an accepted image
   * @throws com.zepto.common.exception.BusinessException if the product has too many images
   */
  ProductImageResponse upload(AuthenticatedUser actor, Long productId, byte[] content);

  /**
   * Removes an image from a product and from storage.
   *
   * @param actor current vendor or administrator
   * @param productId product id
   * @param imageId image id
   */
  void delete(AuthenticatedUser actor, Long productId, Long imageId);
}

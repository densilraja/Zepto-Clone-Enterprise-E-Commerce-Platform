package com.zepto.productimage.service.impl;

import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.product.dto.ProductImageResponse;
import com.zepto.product.entity.Product;
import com.zepto.product.mapper.ProductMapper;
import com.zepto.product.service.ProductService;
import com.zepto.productimage.entity.ProductImage;
import com.zepto.productimage.repository.ProductImageRepository;
import com.zepto.productimage.service.ImageValidator;
import com.zepto.productimage.service.ProductImageService;
import com.zepto.productimage.storage.FileStorageService;
import com.zepto.productimage.storage.StorageProperties;
import com.zepto.security.AuthenticatedUser;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Default {@link ProductImageService}. Storage keys are random UUIDs; a stored file is removed
 * again if the database transaction rolls back, and a deleted image's file is removed only after
 * commit.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductImageServiceImpl implements ProductImageService {

  private final ProductService productService;
  private final ProductImageRepository imageRepository;
  private final FileStorageService storage;
  private final ImageValidator validator;
  private final StorageProperties properties;
  private final ProductMapper productMapper;

  /** {@inheritDoc} */
  @Override
  @Transactional
  public ProductImageResponse upload(AuthenticatedUser actor, Long productId, byte[] content) {
    Product product = productService.requireManageable(actor, productId);
    ImageValidator.ImageType type = validator.validate(content);
    long count = imageRepository.countByProductId(productId);
    if (count >= properties.maxImagesPerProduct()) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION,
          "A product can have at most " + properties.maxImagesPerProduct() + " images");
    }
    String key = "products/" + productId + "/" + UUID.randomUUID() + "." + type.extension();
    String url = storage.store(key, content, type.mimeType());
    afterRollback(() -> storage.delete(key));
    ProductImage image =
        imageRepository.save(
            ProductImage.builder()
                .product(product)
                .storageKey(key)
                .url(url)
                .contentType(type.mimeType())
                .sizeBytes(content.length)
                .sortOrder((int) count)
                .build());
    log.info("Stored image {} for product {}", image.getId(), productId);
    return productMapper.toImageResponse(image);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void delete(AuthenticatedUser actor, Long productId, Long imageId) {
    productService.requireManageable(actor, productId);
    ProductImage image =
        imageRepository
            .findByIdAndProductId(imageId, productId)
            .orElseThrow(() -> ResourceNotFoundException.of("Image", imageId));
    imageRepository.delete(image);
    String key = image.getStorageKey();
    afterCommit(() -> storage.delete(key));
    log.info("Deleted image {} of product {}", imageId, productId);
  }

  /**
   * Runs an action after the current transaction commits.
   *
   * @param action the action
   */
  private static void afterCommit(Runnable action) {
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            action.run();
          }
        });
  }

  /**
   * Runs an action if the current transaction rolls back.
   *
   * @param action the action
   */
  private static void afterRollback(Runnable action) {
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCompletion(int status) {
            if (status == STATUS_ROLLED_BACK) {
              action.run();
            }
          }
        });
  }
}

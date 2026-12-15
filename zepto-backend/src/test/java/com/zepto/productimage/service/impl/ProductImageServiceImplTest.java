package com.zepto.productimage.service.impl;

import static com.zepto.support.Entities.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InvalidFileException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.product.dto.ProductImageResponse;
import com.zepto.product.entity.Product;
import com.zepto.product.mapper.ProductMapper;
import com.zepto.product.service.ProductService;
import com.zepto.productimage.entity.ProductImage;
import com.zepto.productimage.repository.ProductImageRepository;
import com.zepto.productimage.service.ImageValidator;
import com.zepto.productimage.service.ImageValidator.ImageType;
import com.zepto.productimage.storage.FileStorageService;
import com.zepto.productimage.storage.StorageProperties;
import com.zepto.security.AuthenticatedUser;
import com.zepto.user.entity.UserRole;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Unit tests for {@link ProductImageServiceImpl}. */
@ExtendWith(MockitoExtension.class)
class ProductImageServiceImplTest {

  private static final AuthenticatedUser ACTOR =
      new AuthenticatedUser(10L, "vendor@shop.in", UserRole.VENDOR);
  private static final byte[] PNG_BYTES = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

  @Mock private ProductService productService;
  @Mock private ProductImageRepository imageRepository;
  @Mock private FileStorageService storage;
  @Mock private ImageValidator validator;
  @Mock private ProductMapper productMapper;

  private ProductImageServiceImpl service;

  @BeforeEach
  void setUp() {
    TransactionSynchronizationManager.initSynchronization();
    StorageProperties properties =
        new StorageProperties(
            StorageProperties.Type.LOCAL,
            "/tmp/uploads",
            "http://localhost:8080/uploads",
            5_242_880L,
            3,
            null);
    service =
        new ProductImageServiceImpl(
            productService, imageRepository, storage, validator, properties, productMapper);
  }

  @AfterEach
  void tearDown() {
    TransactionSynchronizationManager.clearSynchronization();
  }

  @Test
  @DisplayName("upload stores validated image, saves metadata with sortOrder, and returns response")
  void uploadSuccess() {
    Product product = product(100L);
    when(productService.requireManageable(ACTOR, 100L)).thenReturn(product);
    when(validator.validate(PNG_BYTES)).thenReturn(ImageType.PNG);
    when(imageRepository.countByProductId(100L)).thenReturn(2L);
    when(storage.store(anyString(), eq(PNG_BYTES), eq("image/png")))
        .thenAnswer(inv -> "http://localhost:8080/uploads/" + inv.getArgument(0, String.class));
    when(imageRepository.save(any(ProductImage.class)))
        .thenAnswer(inv -> withId(inv.getArgument(0, ProductImage.class), 55L));
    ProductImageResponse expected =
        new ProductImageResponse(55L, "http://localhost:8080/uploads/products/100/img.png", 2);
    when(productMapper.toImageResponse(any(ProductImage.class))).thenReturn(expected);

    ProductImageResponse result = service.upload(ACTOR, 100L, PNG_BYTES);

    assertThat(result).isEqualTo(expected);
    ArgumentCaptor<ProductImage> imageCaptor = ArgumentCaptor.forClass(ProductImage.class);
    verify(imageRepository).save(imageCaptor.capture());
    ProductImage saved = imageCaptor.getValue();
    assertThat(saved.getProduct()).isSameAs(product);
    assertThat(saved.getStorageKey()).startsWith("products/100/").endsWith(".png");
    assertThat(saved.getContentType()).isEqualTo("image/png");
    assertThat(saved.getSizeBytes()).isEqualTo(PNG_BYTES.length);
    assertThat(saved.getSortOrder()).isEqualTo(2);

    List<TransactionSynchronization> syncs =
        TransactionSynchronizationManager.getSynchronizations();
    assertThat(syncs).hasSize(1);
    syncs.getFirst().afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
    verify(storage, never()).delete(anyString());
  }

  @Test
  @DisplayName("upload deletes stored file when transaction rolls back")
  void uploadDeletesFileOnRollback() {
    Product product = product(100L);
    when(productService.requireManageable(ACTOR, 100L)).thenReturn(product);
    when(validator.validate(PNG_BYTES)).thenReturn(ImageType.JPEG);
    when(imageRepository.countByProductId(100L)).thenReturn(0L);
    when(storage.store(anyString(), eq(PNG_BYTES), eq("image/jpeg")))
        .thenReturn("http://localhost:8080/uploads/key.jpg");
    when(imageRepository.save(any(ProductImage.class)))
        .thenAnswer(inv -> withId(inv.getArgument(0, ProductImage.class), 56L));
    when(productMapper.toImageResponse(any(ProductImage.class)))
        .thenReturn(new ProductImageResponse(56L, "http://localhost:8080/uploads/key.jpg", 0));

    service.upload(ACTOR, 100L, PNG_BYTES);

    ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
    verify(storage).store(keyCaptor.capture(), eq(PNG_BYTES), eq("image/jpeg"));
    List<TransactionSynchronization> syncs =
        TransactionSynchronizationManager.getSynchronizations();
    syncs.getFirst().afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
    verify(storage).delete(keyCaptor.getValue());
  }

  @Test
  @DisplayName("upload fails when product cannot be managed by actor")
  void uploadProductNotFound() {
    when(productService.requireManageable(ACTOR, 100L))
        .thenThrow(ResourceNotFoundException.of("Product", 100L));

    assertThatThrownBy(() -> service.upload(ACTOR, 100L, PNG_BYTES))
        .isInstanceOf(ResourceNotFoundException.class);
    verifyNoInteractions(validator, imageRepository, storage);
  }

  @Test
  @DisplayName("upload fails when image validation rejects bytes")
  void uploadInvalidImage() {
    when(productService.requireManageable(ACTOR, 100L)).thenReturn(product(100L));
    when(validator.validate(PNG_BYTES))
        .thenThrow(new InvalidFileException("Only JPEG, PNG and WebP images are accepted"));

    assertThatThrownBy(() -> service.upload(ACTOR, 100L, PNG_BYTES))
        .isInstanceOf(InvalidFileException.class);
    verifyNoInteractions(imageRepository, storage);
  }

  @Test
  @DisplayName("upload fails when product already has maximum number of images")
  void uploadMaxImagesExceeded() {
    when(productService.requireManageable(ACTOR, 100L)).thenReturn(product(100L));
    when(validator.validate(PNG_BYTES)).thenReturn(ImageType.PNG);
    when(imageRepository.countByProductId(100L)).thenReturn(3L);

    assertThatThrownBy(() -> service.upload(ACTOR, 100L, PNG_BYTES))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
    verifyNoInteractions(storage);
    verify(imageRepository, never()).save(any());
  }

  @Test
  @DisplayName("delete removes DB record immediately and deletes stored file only after commit")
  void deleteSuccess() {
    Product product = product(100L);
    ProductImage image =
        withId(
            ProductImage.builder()
                .product(product)
                .storageKey("products/100/abc.png")
                .url("http://localhost:8080/uploads/products/100/abc.png")
                .contentType("image/png")
                .sizeBytes(128L)
                .sortOrder(0)
                .build(),
            77L);
    when(productService.requireManageable(ACTOR, 100L)).thenReturn(product);
    when(imageRepository.findByIdAndProductId(77L, 100L)).thenReturn(Optional.of(image));

    service.delete(ACTOR, 100L, 77L);

    verify(imageRepository).delete(image);
    verify(storage, never()).delete(anyString());
    List<TransactionSynchronization> syncs =
        TransactionSynchronizationManager.getSynchronizations();
    assertThat(syncs).hasSize(1);
    syncs.getFirst().afterCommit();
    verify(storage).delete("products/100/abc.png");
  }

  @Test
  @DisplayName("delete fails when image does not belong to product")
  void deleteImageNotFound() {
    when(productService.requireManageable(ACTOR, 100L)).thenReturn(product(100L));
    when(imageRepository.findByIdAndProductId(77L, 100L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.delete(ACTOR, 100L, 77L))
        .isInstanceOf(ResourceNotFoundException.class);
    verify(imageRepository, never()).delete(any());
    verifyNoInteractions(storage);
  }

  @Test
  @DisplayName("delete fails when product is not manageable by actor")
  void deleteProductNotFound() {
    when(productService.requireManageable(ACTOR, 100L))
        .thenThrow(ResourceNotFoundException.of("Product", 100L));

    assertThatThrownBy(() -> service.delete(ACTOR, 100L, 77L))
        .isInstanceOf(ResourceNotFoundException.class);
    verifyNoInteractions(imageRepository, storage);
  }

  private static Product product(long id) {
    return withId(
        Product.builder().name("Organic Milk").price(new BigDecimal("65.00")).build(), id);
  }
}

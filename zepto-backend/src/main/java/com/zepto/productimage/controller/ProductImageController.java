package com.zepto.productimage.controller;

import com.zepto.common.exception.InvalidFileException;
import com.zepto.common.web.ApiResponse;
import com.zepto.product.dto.ProductImageResponse;
import com.zepto.productimage.service.ProductImageService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Product image upload and removal. VENDOR (own products) or ADMIN. */
@RestController
@RequestMapping("/api/v1/manage/products/{productId}/images")
@RequiredArgsConstructor
@PreAuthorize(Roles.VENDOR_OR_ADMIN)
@Tag(name = "Product images", description = "Upload and delete product images. VENDOR or ADMIN.")
public class ProductImageController {

  private final ProductImageService imageService;

  /**
   * Uploads an image. The type is detected from the file content; the file name is ignored.
   *
   * @param actor current user
   * @param productId product id
   * @param file multipart file named {@code file}
   * @return 201 with the stored image
   */
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(summary = "Upload a product image (JPEG, PNG or WebP)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Stored")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "INVALID_FILE")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "BUSINESS_RULE_VIOLATION (too many images)")
  public ResponseEntity<ApiResponse<ProductImageResponse>> upload(
      @CurrentUser AuthenticatedUser actor,
      @PathVariable Long productId,
      @RequestPart("file") MultipartFile file) {
    byte[] content;
    try {
      content = file.getBytes();
    } catch (IOException ex) {
      throw new InvalidFileException("Could not read the uploaded file", ex);
    }
    ProductImageResponse image = imageService.upload(actor, productId, content);
    return ResponseEntity.created(URI.create(image.url()))
        .body(ApiResponse.ok("Product image uploaded successfully", image));
  }

  /**
   * Deletes an image.
   *
   * @param actor current user
   * @param productId product id
   * @param imageId image id
   * @return 200
   */
  @DeleteMapping("/{imageId}")
  @Operation(summary = "Delete a product image")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Deleted")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<Void>> delete(
      @CurrentUser AuthenticatedUser actor,
      @PathVariable Long productId,
      @PathVariable Long imageId) {
    imageService.delete(actor, productId, imageId);
    return ResponseEntity.ok(ApiResponse.ok("Product image deleted successfully"));
  }
}

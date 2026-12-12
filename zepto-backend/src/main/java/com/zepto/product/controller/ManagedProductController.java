package com.zepto.product.controller;

import com.zepto.common.web.PageResponse;
import com.zepto.product.dto.ProductRequest;
import com.zepto.product.dto.ProductResponse;
import com.zepto.product.dto.ProductSearchCriteria;
import com.zepto.product.service.ProductService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Product management for vendors (own products) and administrators (all products). The same
 * endpoints serve both roles; the service scopes results and enforces ownership.
 */
@RestController
@RequestMapping("/api/v1/manage/products")
@RequiredArgsConstructor
@PreAuthorize(Roles.VENDOR_OR_ADMIN)
@Tag(
    name = "Product management",
    description = "Create, update and delete products. VENDOR (own products) or ADMIN.")
public class ManagedProductController {

  private final ProductService productService;

  /**
   * Lists manageable products, including inactive ones.
   *
   * @param actor current user
   * @param q name or brand fragment
   * @param categoryId category filter
   * @param pageable page, size (max 100) and sort
   * @return one page of products
   */
  @GetMapping
  @Operation(summary = "List products I can manage")
  @ApiResponse(responseCode = "200", description = "Page of products")
  @ApiResponse(responseCode = "403", description = "ACCESS_DENIED or VENDOR_NOT_APPROVED")
  public PageResponse<ProductResponse> list(
      @CurrentUser AuthenticatedUser actor,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) Long categoryId,
      @ParameterObject @PageableDefault(sort = "name") Pageable pageable) {
    return productService.searchManaged(
        actor, new ProductSearchCriteria(q, categoryId, null, null, null, null), pageable);
  }

  /**
   * Returns one manageable product.
   *
   * @param actor current user
   * @param productId product id
   * @return the product
   */
  @GetMapping("/{productId}")
  @Operation(summary = "Get a product I can manage")
  @ApiResponse(responseCode = "200", description = "Product")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND (or another vendor's)")
  public ProductResponse get(@CurrentUser AuthenticatedUser actor, @PathVariable Long productId) {
    return productService.getManaged(actor, productId);
  }

  /**
   * Creates a product.
   *
   * @param actor current user
   * @param request product data
   * @return 201 with {@code Location}
   */
  @PostMapping
  @Operation(summary = "Create a product")
  @ApiResponse(responseCode = "201", description = "Created")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND (category)")
  @ApiResponse(responseCode = "409", description = "RESOURCE_ALREADY_EXISTS")
  public ResponseEntity<ProductResponse> create(
      @CurrentUser AuthenticatedUser actor, @Valid @RequestBody ProductRequest request) {
    ProductResponse created = productService.create(actor, request);
    return ResponseEntity.created(URI.create("/api/v1/manage/products/" + created.id()))
        .body(created);
  }

  /**
   * Updates a product.
   *
   * @param actor current user
   * @param productId product id
   * @param request new data
   * @return the updated product
   */
  @PutMapping("/{productId}")
  @Operation(summary = "Update a product")
  @ApiResponse(responseCode = "200", description = "Updated")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND (or another vendor's)")
  @ApiResponse(
      responseCode = "409",
      description = "RESOURCE_ALREADY_EXISTS or CONCURRENT_MODIFICATION")
  public ProductResponse update(
      @CurrentUser AuthenticatedUser actor,
      @PathVariable Long productId,
      @Valid @RequestBody ProductRequest request) {
    return productService.update(actor, productId, request);
  }

  /**
   * Soft-deletes a product.
   *
   * @param actor current user
   * @param productId product id
   * @return 204
   */
  @DeleteMapping("/{productId}")
  @Operation(summary = "Delete a product (soft delete)")
  @ApiResponse(responseCode = "204", description = "Deleted")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND (or another vendor's)")
  public ResponseEntity<Void> delete(
      @CurrentUser AuthenticatedUser actor, @PathVariable Long productId) {
    productService.delete(actor, productId);
    return ResponseEntity.noContent().build();
  }
}

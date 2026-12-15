package com.zepto.product.controller;

import com.zepto.common.web.ApiResponse;
import com.zepto.common.web.PageResponse;
import com.zepto.product.dto.ProductResponse;
import com.zepto.product.dto.ProductSearchCriteria;
import com.zepto.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public product search and details. */
@Validated
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(name = "Products", description = "Search and view products. Public.")
public class ProductController {

  private final ProductService productService;

  /**
   * Searches purchasable products.
   *
   * @param q name or brand fragment
   * @param categoryId category filter
   * @param minPrice minimum price
   * @param maxPrice maximum price
   * @param inStock only products with stock
   * @param pageable page, size (max 100) and sort, for example {@code sort=price,asc}
   * @return one page of products
   */
  @GetMapping
  @Operation(summary = "Search products")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of products")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED or TYPE_MISMATCH")
  public ResponseEntity<ApiResponse<PageResponse<ProductResponse>>> search(
      @Parameter(description = "Name or brand fragment")
          @RequestParam(required = false)
          @Size(max = 100)
          String q,
      @RequestParam(required = false) Long categoryId,
      @RequestParam(required = false) @DecimalMin("0") BigDecimal minPrice,
      @RequestParam(required = false) @DecimalMin("0") BigDecimal maxPrice,
      @RequestParam(required = false) Boolean inStock,
      @ParameterObject @PageableDefault(sort = "name") Pageable pageable) {
    PageResponse<ProductResponse> products =
        productService.search(
            new ProductSearchCriteria(q, categoryId, minPrice, maxPrice, inStock, null), pageable);
    return ResponseEntity.ok(ApiResponse.ok("Products fetched successfully", products));
  }

  /**
   * Returns one purchasable product.
   *
   * @param productId product id
   * @return the product
   */
  @GetMapping("/{productId}")
  @Operation(summary = "Get a product")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Product")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<ProductResponse>> get(@PathVariable Long productId) {
    return ResponseEntity.ok(
        ApiResponse.ok("Product fetched successfully", productService.getVisible(productId)));
  }
}

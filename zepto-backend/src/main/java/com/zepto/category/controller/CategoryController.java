package com.zepto.category.controller;

import com.zepto.category.dto.CategoryResponse;
import com.zepto.category.service.CategoryService;
import com.zepto.common.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public, read-only category catalogue. */
@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(name = "Categories", description = "Browse categories. Public.")
public class CategoryController {

  private final CategoryService categoryService;

  /**
   * Lists categories visible to shoppers.
   *
   * @return categories ordered by name
   */
  @GetMapping
  @Operation(summary = "List categories")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Categories")
  public ResponseEntity<ApiResponse<List<CategoryResponse>>> list() {
    return ResponseEntity.ok(ApiResponse.ok("Categories retrieved", categoryService.listVisible()));
  }

  /**
   * Returns one visible category.
   *
   * @param categoryId category id
   * @return the category
   */
  @GetMapping("/{categoryId}")
  @Operation(summary = "Get a category")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Category")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<ApiResponse<CategoryResponse>> get(@PathVariable Long categoryId) {
    return ResponseEntity.ok(
        ApiResponse.ok("Category retrieved", categoryService.getVisible(categoryId)));
  }
}

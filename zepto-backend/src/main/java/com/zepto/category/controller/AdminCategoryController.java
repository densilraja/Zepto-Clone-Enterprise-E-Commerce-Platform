package com.zepto.category.controller;

import com.zepto.category.dto.CategoryRequest;
import com.zepto.category.dto.CategoryResponse;
import com.zepto.category.service.CategoryService;
import com.zepto.common.web.ApiResponse;
import com.zepto.common.web.PageResponse;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.RestController;

/** Category management. ADMIN only. */
@RestController
@RequestMapping("/api/v1/admin/categories")
@RequiredArgsConstructor
@PreAuthorize(Roles.ADMIN)
@Tag(name = "Admin: categories", description = "Create, update and delete categories. ADMIN only.")
public class AdminCategoryController {

  private final CategoryService categoryService;

  /**
   * Lists all non-deleted categories, including inactive ones.
   *
   * @param pageable page, size (max 100) and sort
   * @return one page of categories
   */
  @GetMapping
  @Operation(summary = "List all categories")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of categories")
  public ResponseEntity<ApiResponse<PageResponse<CategoryResponse>>> list(
      @ParameterObject @PageableDefault(sort = "name") Pageable pageable) {
    return ResponseEntity.ok(
        ApiResponse.ok("Categories retrieved", categoryService.listAll(pageable)));
  }

  /**
   * Creates a category.
   *
   * @param request category data
   * @return 201 with {@code Location}
   */
  @PostMapping
  @Operation(summary = "Create a category")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Created")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "RESOURCE_ALREADY_EXISTS")
  public ResponseEntity<ApiResponse<CategoryResponse>> create(
      @Valid @RequestBody CategoryRequest request) {
    CategoryResponse created = categoryService.create(request);
    return ResponseEntity.created(URI.create("/api/v1/categories/" + created.id()))
        .body(ApiResponse.ok("Category created", created));
  }

  /**
   * Updates a category.
   *
   * @param categoryId category id
   * @param request new data
   * @return the updated category
   */
  @PutMapping("/{categoryId}")
  @Operation(summary = "Update a category")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Updated")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "RESOURCE_ALREADY_EXISTS")
  public ResponseEntity<ApiResponse<CategoryResponse>> update(
      @PathVariable Long categoryId, @Valid @RequestBody CategoryRequest request) {
    return ResponseEntity.ok(
        ApiResponse.ok("Category updated", categoryService.update(categoryId, request)));
  }

  /**
   * Soft-deletes a category.
   *
   * @param categoryId category id
   * @return 200 confirmation
   */
  @DeleteMapping("/{categoryId}")
  @Operation(summary = "Delete a category (soft delete)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Deleted")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "RESOURCE_NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "422",
      description = "BUSINESS_RULE_VIOLATION (has products)")
  public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long categoryId) {
    categoryService.delete(categoryId);
    return ResponseEntity.ok(ApiResponse.ok("Category deleted"));
  }
}

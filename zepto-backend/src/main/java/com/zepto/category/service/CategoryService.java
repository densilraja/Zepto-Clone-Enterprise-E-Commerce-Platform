package com.zepto.category.service;

import com.zepto.category.dto.CategoryRequest;
import com.zepto.category.dto.CategoryResponse;
import com.zepto.category.entity.Category;
import com.zepto.common.web.PageResponse;
import java.util.List;
import org.springframework.data.domain.Pageable;

/** Category catalogue: public listing and admin management. */
public interface CategoryService {

  /**
   * Lists categories visible to shoppers.
   *
   * @return active categories ordered by name
   */
  List<CategoryResponse> listVisible();

  /**
   * Returns a visible category.
   *
   * @param id category id
   * @return the category
   * @throws com.zepto.common.exception.ResourceNotFoundException if missing, inactive or deleted
   */
  CategoryResponse getVisible(Long id);

  /**
   * Lists all non-deleted categories for administrators.
   *
   * @param pageable page request
   * @return one page of categories
   */
  PageResponse<CategoryResponse> listAll(Pageable pageable);

  /**
   * Creates a category.
   *
   * @param request category data
   * @return the created category
   * @throws com.zepto.common.exception.ResourceAlreadyExistsException if the name is taken
   */
  CategoryResponse create(CategoryRequest request);

  /**
   * Updates a category.
   *
   * @param id category id
   * @param request new data
   * @return the updated category
   */
  CategoryResponse update(Long id, CategoryRequest request);

  /**
   * Soft-deletes a category that has no remaining products.
   *
   * @param id category id
   * @throws com.zepto.common.exception.BusinessException if products still use it
   */
  void delete(Long id);

  /**
   * Loads a non-deleted category entity for other modules.
   *
   * @param id category id
   * @return the category
   */
  Category require(Long id);
}

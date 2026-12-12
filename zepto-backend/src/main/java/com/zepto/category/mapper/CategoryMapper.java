package com.zepto.category.mapper;

import com.zepto.category.dto.CategoryResponse;
import com.zepto.category.entity.Category;
import org.mapstruct.Mapper;

/** Maps {@link Category} entities to API responses. */
@Mapper
public interface CategoryMapper {

  /**
   * Converts a category to a response.
   *
   * @param category the category
   * @return the response
   */
  CategoryResponse toResponse(Category category);
}

package com.zepto.category.service.impl;

import com.zepto.category.dto.CategoryRequest;
import com.zepto.category.dto.CategoryResponse;
import com.zepto.category.entity.Category;
import com.zepto.category.mapper.CategoryMapper;
import com.zepto.category.repository.CategoryRepository;
import com.zepto.category.service.CategoryService;
import com.zepto.common.cache.CacheNames;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.product.repository.ProductRepository;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link CategoryService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

  private final CategoryRepository categoryRepository;
  private final ProductRepository productRepository;
  private final CategoryMapper categoryMapper;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Cacheable(CacheNames.CATEGORIES_VISIBLE)
  @Transactional(readOnly = true)
  public List<CategoryResponse> listVisible() {
    return categoryRepository.findByActiveTrueAndDeletedAtIsNullOrderByNameAsc().stream()
        .map(categoryMapper::toResponse)
        .toList();
  }

  /** {@inheritDoc} */
  @Override
  @Cacheable(value = CacheNames.CATEGORY_BY_ID, key = "#id")
  @Transactional(readOnly = true)
  public CategoryResponse getVisible(Long id) {
    Category category = require(id);
    if (!category.isVisible()) {
      throw ResourceNotFoundException.of("Category", id);
    }
    return categoryMapper.toResponse(category);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<CategoryResponse> listAll(Pageable pageable) {
    return PageResponse.from(
        categoryRepository.findByDeletedAtIsNull(pageable), categoryMapper::toResponse);
  }

  /** {@inheritDoc} */
  @Override
  @Caching(
      evict = {
        @CacheEvict(value = CacheNames.CATEGORIES_VISIBLE, allEntries = true),
        @CacheEvict(value = CacheNames.CATEGORY_BY_ID, allEntries = true)
      })
  @Transactional
  public CategoryResponse create(CategoryRequest request) {
    String name = request.name().trim();
    if (categoryRepository.existsByNameIgnoreCase(name)) {
      throw new ResourceAlreadyExistsException("A category named '" + name + "' already exists");
    }
    Category category =
        Category.builder()
            .name(name)
            .description(request.description())
            .imageUrl(request.imageUrl())
            .build();
    category.setActive(request.active() == null || request.active());
    categoryRepository.save(category);
    log.info("Created category {}", category.getId());
    return categoryMapper.toResponse(category);
  }

  /** {@inheritDoc} */
  @Override
  @Caching(
      evict = {
        @CacheEvict(value = CacheNames.CATEGORIES_VISIBLE, allEntries = true),
        @CacheEvict(value = CacheNames.CATEGORY_BY_ID, allEntries = true)
      })
  @Transactional
  public CategoryResponse update(Long id, CategoryRequest request) {
    Category category = require(id);
    String name = request.name().trim();
    if (!category.getName().equalsIgnoreCase(name)
        && categoryRepository.existsByNameIgnoreCase(name)) {
      throw new ResourceAlreadyExistsException("A category named '" + name + "' already exists");
    }
    category.setName(name);
    category.setDescription(request.description());
    category.setImageUrl(request.imageUrl());
    if (request.active() != null) {
      category.setActive(request.active());
    }
    log.info("Updated category {}", id);
    return categoryMapper.toResponse(category);
  }

  /** {@inheritDoc} */
  @Override
  @Caching(
      evict = {
        @CacheEvict(value = CacheNames.CATEGORIES_VISIBLE, allEntries = true),
        @CacheEvict(value = CacheNames.CATEGORY_BY_ID, allEntries = true)
      })
  @Transactional
  public void delete(Long id) {
    Category category = require(id);
    if (productRepository.existsByCategoryIdAndDeletedAtIsNull(id)) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION,
          "Category still has products; move or delete them first");
    }
    category.setDeletedAt(clock.instant());
    category.setActive(false);
    log.info("Soft-deleted category {}", id);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Category require(Long id) {
    return categoryRepository
        .findByIdAndDeletedAtIsNull(id)
        .orElseThrow(() -> ResourceNotFoundException.of("Category", id));
  }
}

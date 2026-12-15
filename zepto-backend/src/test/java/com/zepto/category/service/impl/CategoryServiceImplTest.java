package com.zepto.category.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.zepto.category.dto.CategoryRequest;
import com.zepto.category.dto.CategoryResponse;
import com.zepto.category.entity.Category;
import com.zepto.category.mapper.CategoryMapperImpl;
import com.zepto.category.repository.CategoryRepository;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.product.repository.ProductRepository;
import com.zepto.support.Entities;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/** Unit tests for {@link CategoryServiceImpl} CRUD, visibility and soft-delete rules. */
@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");

  @Mock private CategoryRepository categoryRepository;
  @Mock private ProductRepository productRepository;

  private CategoryServiceImpl service;

  @BeforeEach
  void setUp() {
    service =
        new CategoryServiceImpl(
            categoryRepository,
            productRepository,
            new CategoryMapperImpl(),
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void listVisibleReturnsActiveCategories() {
    Category fruits = category(1L, "Fruits", true);
    given(categoryRepository.findByActiveTrueAndDeletedAtIsNullOrderByNameAsc())
        .willReturn(List.of(fruits));

    List<CategoryResponse> result = service.listVisible();

    assertThat(result).hasSize(1);
    assertThat(result.getFirst().name()).isEqualTo("Fruits");
  }

  @Test
  void getVisibleReturnsActiveCategory() {
    Category fruits = category(1L, "Fruits", true);
    given(categoryRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(fruits));

    CategoryResponse response = service.getVisible(1L);

    assertThat(response.id()).isEqualTo(1L);
    assertThat(response.name()).isEqualTo("Fruits");
  }

  @Test
  void getVisibleThrowsWhenCategoryIsInactive() {
    Category hidden = category(2L, "Seasonal", false);
    given(categoryRepository.findByIdAndDeletedAtIsNull(2L)).willReturn(Optional.of(hidden));

    assertThatThrownBy(() -> service.getVisible(2L)).isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void getVisibleThrowsWhenCategoryNotFound() {
    given(categoryRepository.findByIdAndDeletedAtIsNull(99L)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.getVisible(99L)).isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void listAllReturnsPagedCategories() {
    Pageable pageable = PageRequest.of(0, 10);
    Category fruits = category(1L, "Fruits", true);
    Category hidden = category(2L, "Hidden", false);
    given(categoryRepository.findByDeletedAtIsNull(pageable))
        .willReturn(new PageImpl<>(List.of(fruits, hidden)));

    PageResponse<CategoryResponse> page = service.listAll(pageable);

    assertThat(page.content()).hasSize(2);
    assertThat(page.content().get(1).active()).isFalse();
  }

  @Test
  void createTrimsNameDefaultsActiveToTrueAndSaves() {
    CategoryRequest request =
        new CategoryRequest("  Dairy & Eggs ", "Fresh dairy", "/img/dairy.png", null);
    given(categoryRepository.existsByNameIgnoreCase("Dairy & Eggs")).willReturn(false);

    CategoryResponse response = service.create(request);

    assertThat(response.name()).isEqualTo("Dairy & Eggs");
    assertThat(response.active()).isTrue();
    verify(categoryRepository).save(any(Category.class));
  }

  @Test
  void createRespectsExplicitInactiveFlag() {
    CategoryRequest request =
        new CategoryRequest("Draft Category", "Hidden", "/img/draft.png", false);
    given(categoryRepository.existsByNameIgnoreCase("Draft Category")).willReturn(false);

    CategoryResponse response = service.create(request);

    assertThat(response.active()).isFalse();
    verify(categoryRepository).save(any(Category.class));
  }

  @Test
  void createRejectsDuplicateName() {
    CategoryRequest request = new CategoryRequest("  Fruits ", "Fresh", "/img/fruits.png", true);
    given(categoryRepository.existsByNameIgnoreCase("Fruits")).willReturn(true);

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(ResourceAlreadyExistsException.class)
        .hasMessageContaining("Fruits");

    verify(categoryRepository, never()).save(any());
  }

  @Test
  void updateChangesFieldsAndChecksNewNameUniqueness() {
    Category existing = category(1L, "Fruits", true);
    given(categoryRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));
    given(categoryRepository.existsByNameIgnoreCase("Fresh Fruits")).willReturn(false);

    CategoryResponse response =
        service.update(1L, new CategoryRequest(" Fresh Fruits ", "Updated", "/img/new.png", false));

    assertThat(response.name()).isEqualTo("Fresh Fruits");
    assertThat(response.description()).isEqualTo("Updated");
    assertThat(response.imageUrl()).isEqualTo("/img/new.png");
    assertThat(response.active()).isFalse();
  }

  @Test
  void updateAllowsSameNameCaseInsensitivelyAndKeepsActiveWhenNull() {
    Category existing = category(1L, "Fruits", false);
    given(categoryRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));

    CategoryResponse response =
        service.update(1L, new CategoryRequest(" fruits ", "Updated", "/img/fruits.png", null));

    assertThat(response.name()).isEqualTo("fruits");
    assertThat(response.active()).isFalse();
    verify(categoryRepository, never()).existsByNameIgnoreCase(anyString());
  }

  @Test
  void updateRejectsDuplicateNewName() {
    Category existing = category(1L, "Fruits", true);
    given(categoryRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));
    given(categoryRepository.existsByNameIgnoreCase("Dairy")).willReturn(true);

    assertThatThrownBy(
            () -> service.update(1L, new CategoryRequest("Dairy", "Desc", "/img/d.png", true)))
        .isInstanceOf(ResourceAlreadyExistsException.class)
        .hasMessageContaining("Dairy");
  }

  @Test
  void updateThrowsWhenCategoryNotFound() {
    given(categoryRepository.findByIdAndDeletedAtIsNull(50L)).willReturn(Optional.empty());

    assertThatThrownBy(
            () -> service.update(50L, new CategoryRequest("Dairy", "Desc", "/img/d.png", true)))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void deleteSoftDeletesEmptyCategory() {
    Category existing = category(1L, "Fruits", true);
    given(categoryRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));
    given(productRepository.existsByCategoryIdAndDeletedAtIsNull(1L)).willReturn(false);

    service.delete(1L);

    assertThat(existing.getDeletedAt()).isEqualTo(NOW);
    assertThat(existing.isActive()).isFalse();
  }

  @Test
  void deleteRejectsCategoryWithActiveProducts() {
    Category existing = category(1L, "Fruits", true);
    given(categoryRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));
    given(productRepository.existsByCategoryIdAndDeletedAtIsNull(1L)).willReturn(true);

    assertThatThrownBy(() -> service.delete(1L))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("still has products")
        .extracting("errorCode")
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);

    assertThat(existing.getDeletedAt()).isNull();
    assertThat(existing.isActive()).isTrue();
  }

  @Test
  void deleteThrowsWhenCategoryNotFound() {
    given(categoryRepository.findByIdAndDeletedAtIsNull(77L)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.delete(77L)).isInstanceOf(ResourceNotFoundException.class);
  }

  private static Category category(long id, String name, boolean active) {
    Category category =
        Entities.withId(
            Category.builder()
                .name(name)
                .description("Desc")
                .imageUrl("/img/" + id + ".png")
                .build(),
            id);
    category.setActive(active);
    return category;
  }
}

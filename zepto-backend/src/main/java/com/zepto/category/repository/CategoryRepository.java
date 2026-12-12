package com.zepto.category.repository;

import com.zepto.category.entity.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for {@link Category}. */
public interface CategoryRepository extends JpaRepository<Category, Long> {

  /**
   * Tells whether a name is taken, ignoring case.
   *
   * @param name category name
   * @return {@code true} if taken
   */
  boolean existsByNameIgnoreCase(String name);

  /**
   * Finds a non-deleted category.
   *
   * @param id category id
   * @return the category, if it exists and is not deleted
   */
  Optional<Category> findByIdAndDeletedAtIsNull(Long id);

  /**
   * Lists categories visible to shoppers, ordered by name.
   *
   * @return active, non-deleted categories
   */
  List<Category> findByActiveTrueAndDeletedAtIsNullOrderByNameAsc();

  /**
   * Lists every non-deleted category for administrators.
   *
   * @param pageable page request
   * @return one page of categories
   */
  Page<Category> findByDeletedAtIsNull(Pageable pageable);
}

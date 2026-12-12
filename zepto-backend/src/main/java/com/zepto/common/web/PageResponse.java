package com.zepto.common.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * Stable JSON shape for every paginated list endpoint. It deliberately does not expose Spring's
 * {@link Page} serialisation, which is not a stable API.
 *
 * @param content items on this page
 * @param page zero-based page index
 * @param size requested page size
 * @param totalElements total number of items across all pages
 * @param totalPages total number of pages
 * @param first whether this is the first page
 * @param last whether this is the last page
 * @param <T> item type
 */
@Schema(description = "One page of results")
public record PageResponse<T>(
    List<T> content,
    int page,
    int size,
    long totalElements,
    int totalPages,
    boolean first,
    boolean last) {

  /**
   * Creates a defensive copy of the content list.
   *
   * @param content items on this page
   * @param page zero-based page index
   * @param size requested page size
   * @param totalElements total number of items across all pages
   * @param totalPages total number of pages
   * @param first whether this is the first page
   * @param last whether this is the last page
   */
  public PageResponse {
    content = List.copyOf(content);
  }

  /**
   * Builds a page response from a Spring Data page whose content is already mapped.
   *
   * @param page the page of DTOs
   * @param <T> item type
   * @return the page response
   */
  public static <T> PageResponse<T> from(Page<T> page) {
    return new PageResponse<>(
        page.getContent(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages(),
        page.isFirst(),
        page.isLast());
  }

  /**
   * Builds a page response from a page of entities, mapping each item.
   *
   * @param page the page of source items
   * @param mapper function that converts one item to its DTO
   * @param <S> source item type
   * @param <T> DTO type
   * @return the page response
   */
  public static <S, T> PageResponse<T> from(Page<S> page, Function<? super S, T> mapper) {
    return from(page.map(mapper));
  }
}

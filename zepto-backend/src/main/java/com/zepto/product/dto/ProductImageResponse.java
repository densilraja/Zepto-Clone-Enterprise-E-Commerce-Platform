package com.zepto.product.dto;

/**
 * One product image.
 *
 * @param id image id
 * @param url public URL
 * @param sortOrder display position, lowest first
 */
public record ProductImageResponse(Long id, String url, int sortOrder) {}

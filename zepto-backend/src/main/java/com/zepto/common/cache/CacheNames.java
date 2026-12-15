package com.zepto.common.cache;

/** Cache region names shared across catalog services and {@link CacheConfig}. */
public final class CacheNames {

  /** Active visible category list shown on the storefront navigation. */
  public static final String CATEGORIES_VISIBLE = "categories:visible";

  /** Single visible category lookup by id. */
  public static final String CATEGORY_BY_ID = "categories:byId";

  /** Single visible product detail lookup by id. */
  public static final String PRODUCT_BY_ID = "products:byId";

  /** Utility class; do not instantiate. */
  private CacheNames() {}
}

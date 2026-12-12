package com.zepto.security;

/**
 * SpEL expressions for {@code @PreAuthorize}, so the role matrix in {@code docs/SECURITY_MODEL.md}
 * is expressed in one place.
 */
public final class Roles {

  /** Administrators only. */
  public static final String ADMIN = "hasRole('ADMIN')";

  /** Customers only. */
  public static final String USER = "hasRole('USER')";

  /** Approved vendors only. */
  public static final String VENDOR = "hasRole('VENDOR')";

  /** Delivery partners only. */
  public static final String DELIVERY_PARTNER = "hasRole('DELIVERY_PARTNER')";

  /** Vendors or administrators. */
  public static final String VENDOR_OR_ADMIN = "hasAnyRole('VENDOR', 'ADMIN')";

  /** Any authenticated account. */
  public static final String AUTHENTICATED = "isAuthenticated()";

  /** Prevents instantiation. */
  private Roles() {}
}

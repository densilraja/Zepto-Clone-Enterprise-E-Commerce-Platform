package com.zepto.user.entity;

/** Roles a user account can have. Exactly one role per account. */
public enum UserRole {
  /** Platform administrator: manages vendors, categories, coupons, orders and users. */
  ADMIN,
  /** Customer: browses products, manages a cart and addresses, places and pays orders. */
  USER,
  /** Seller: manages their own products, inventory and the orders that contain them. */
  VENDOR,
  /** Courier: sees assigned deliveries and updates their status. */
  DELIVERY_PARTNER
}

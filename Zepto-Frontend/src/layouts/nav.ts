import type { UserRole } from '@/api/types';

interface NavItem {
  to: string;
  label: string;
}

/** Navigation for each area of the app. */
export const NAV: Record<'shop' | UserRole, NavItem[]> = {
  shop: [{ to: '/', label: 'Shop' }],
  USER: [
    { to: '/', label: 'Shop' },
    { to: '/orders', label: 'My orders' },
    { to: '/account', label: 'Account' },
  ],
  VENDOR: [
    { to: '/vendor', label: 'Dashboard' },
    { to: '/vendor/products', label: 'Products' },
    { to: '/vendor/inventory', label: 'Inventory' },
    { to: '/vendor/orders', label: 'Orders' },
  ],
  ADMIN: [
    { to: '/admin', label: 'Dashboard' },
    { to: '/admin/orders', label: 'Orders' },
    { to: '/admin/products', label: 'Products' },
    { to: '/admin/categories', label: 'Categories' },
    { to: '/admin/coupons', label: 'Coupons' },
    { to: '/admin/vendors', label: 'Vendors' },
    { to: '/admin/users', label: 'Users' },
    { to: '/admin/payments', label: 'Payments' },
    { to: '/admin/delivery', label: 'Delivery' },
  ],
  DELIVERY_PARTNER: [{ to: '/partner', label: 'My deliveries' }],
};

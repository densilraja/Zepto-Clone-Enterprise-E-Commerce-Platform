import type { UserRole } from '@/api/types';
import type { IconName } from '@/components/Icon';

interface NavItem {
  to: string;
  label: string;
  icon: IconName;
}

/** Navigation for each area of the app. */
export const NAV: Record<'shop' | UserRole, NavItem[]> = {
  shop: [{ to: '/', label: 'Shop', icon: 'home' }],
  USER: [
    { to: '/', label: 'Shop', icon: 'home' },
    { to: '/orders', label: 'My orders', icon: 'box' },
    { to: '/account', label: 'Account', icon: 'user' },
  ],
  VENDOR: [
    { to: '/vendor', label: 'Dashboard', icon: 'chart' },
    { to: '/vendor/products', label: 'Products', icon: 'grid' },
    { to: '/vendor/inventory', label: 'Inventory', icon: 'layers' },
    { to: '/vendor/orders', label: 'Orders', icon: 'box' },
    { to: '/account', label: 'Account', icon: 'user' },
  ],
  ADMIN: [
    { to: '/admin', label: 'Dashboard', icon: 'chart' },
    { to: '/admin/orders', label: 'Orders', icon: 'box' },
    { to: '/admin/products', label: 'Products', icon: 'grid' },
    { to: '/admin/inventory', label: 'Inventory', icon: 'layers' },
    { to: '/admin/categories', label: 'Categories', icon: 'layers' },
    { to: '/admin/coupons', label: 'Coupons', icon: 'tag' },
    { to: '/admin/vendors', label: 'Vendors', icon: 'store' },
    { to: '/admin/users', label: 'Users', icon: 'users' },
    { to: '/admin/payments', label: 'Payments', icon: 'card' },
    { to: '/admin/delivery', label: 'Delivery', icon: 'truck' },
    { to: '/account', label: 'Account', icon: 'user' },
  ],
  DELIVERY_PARTNER: [
    { to: '/partner', label: 'My deliveries', icon: 'truck' },
    { to: '/account', label: 'Account', icon: 'user' },
  ],
};

/** Display name of each staff area, shown above the sidebar navigation. */
export const AREA_LABEL: Partial<Record<UserRole, string>> = {
  ADMIN: 'Admin console',
  VENDOR: 'Seller hub',
  DELIVERY_PARTNER: 'Partner app',
};

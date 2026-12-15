import { lazy, Suspense, type ComponentType } from 'react';
import type { RouteObject } from 'react-router';
import { Spinner } from '@/components/ui';
import { AppLayout } from '@/layouts/AppLayout';
import { ForbiddenPage, NotFoundPage } from '@/pages/StatusPages';
import { RouteError } from './RouteError';
import { GuestOnly, RequireRole } from './guards';

/** Wraps a lazily loaded page in Suspense so each area ships as its own chunk. */
function page(load: () => Promise<{ default: ComponentType }>) {
  const Page = lazy(load);
  return (
    <Suspense fallback={<Spinner />}>
      <Page />
    </Suspense>
  );
}

/** Every route of the app; shared by the browser router and tests. */
export const routes: RouteObject[] = [
  {
    element: <AppLayout />,
    errorElement: <RouteError />,
    children: [
      { index: true, element: page(() => import('@/pages/shop/HomePage')) },
      { path: 'products/:productId', element: page(() => import('@/pages/shop/ProductPage')) },
      {
        element: <GuestOnly />,
        children: [
          { path: 'login', element: page(() => import('@/pages/auth/LoginPage')) },
          {
            path: 'forgot-password',
            element: page(() => import('@/pages/auth/ForgotPasswordPage')),
          },
          { path: 'register', element: page(() => import('@/pages/auth/RegisterPage')) },
          {
            path: 'vendor/register',
            element: page(() => import('@/pages/auth/VendorRegisterPage')),
          },
        ],
      },
      {
        element: <RequireRole roles={['USER']} />,
        children: [
          { path: 'cart', element: page(() => import('@/pages/shop/CartPage')) },
          { path: 'checkout', element: page(() => import('@/pages/shop/CheckoutPage')) },
          { path: 'orders', element: page(() => import('@/pages/shop/OrdersPage')) },
          { path: 'orders/:orderId', element: page(() => import('@/pages/shop/OrderDetailPage')) },
        ],
      },
      {
        element: <RequireRole roles={['USER', 'VENDOR', 'ADMIN', 'DELIVERY_PARTNER']} />,
        children: [{ path: 'account', element: page(() => import('@/pages/shop/AccountPage')) }],
      },
      {
        path: 'vendor',
        element: <RequireRole roles={['VENDOR']} />,
        children: [
          { index: true, element: page(() => import('@/pages/vendor/VendorDashboardPage')) },
          { path: 'products', element: page(() => import('@/pages/manage/ManageProductsPage')) },
          { path: 'inventory', element: page(() => import('@/pages/manage/InventoryPage')) },
          { path: 'orders', element: page(() => import('@/pages/manage/StaffOrdersPage')) },
        ],
      },
      {
        path: 'admin',
        element: <RequireRole roles={['ADMIN']} />,
        children: [
          { index: true, element: page(() => import('@/pages/admin/AdminDashboardPage')) },
          { path: 'orders', element: page(() => import('@/pages/manage/StaffOrdersPage')) },
          { path: 'products', element: page(() => import('@/pages/manage/ManageProductsPage')) },
          { path: 'inventory', element: page(() => import('@/pages/manage/InventoryPage')) },
          { path: 'categories', element: page(() => import('@/pages/admin/CategoriesPage')) },
          { path: 'coupons', element: page(() => import('@/pages/admin/CouponsPage')) },
          { path: 'vendors', element: page(() => import('@/pages/admin/VendorsPage')) },
          { path: 'users', element: page(() => import('@/pages/admin/UsersPage')) },
          { path: 'payments', element: page(() => import('@/pages/admin/PaymentsPage')) },
          { path: 'delivery', element: page(() => import('@/pages/admin/DeliveryPage')) },
        ],
      },
      {
        path: 'partner',
        element: <RequireRole roles={['DELIVERY_PARTNER']} />,
        children: [
          { index: true, element: page(() => import('@/pages/partner/PartnerDeliveriesPage')) },
        ],
      },
      { path: 'forbidden', element: <ForbiddenPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
];

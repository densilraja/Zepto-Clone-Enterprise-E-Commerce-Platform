import { http } from './http';
import type {
  AdminOverview,
  Category,
  CategoryRequest,
  Coupon,
  CouponRequest,
  CreateDeliveryPartnerRequest,
  DailySales,
  DateRange,
  Delivery,
  DeliveryPartner,
  Page,
  Payment,
  PaymentStatus,
  TopProduct,
  User,
  UserRole,
  Vendor,
  VendorStatus,
} from './types';

/** Admin-only endpoints. */
export const adminApi = {
  overview: (range: DateRange) =>
    http.get<AdminOverview>('/admin/analytics/overview', { ...range }),
  sales: (range: DateRange) => http.get<DailySales[]>('/admin/analytics/sales', { ...range }),
  topProducts: (range: DateRange) =>
    http.get<TopProduct[]>('/admin/analytics/top-products', { ...range }),

  categories: (page: number) =>
    http.get<Page<Category>>('/admin/categories', { page, size: 50, sort: 'name' }),
  createCategory: (body: CategoryRequest) => http.post<Category>('/admin/categories', body),
  updateCategory: (id: number, body: CategoryRequest) =>
    http.put<Category>(`/admin/categories/${id}`, body),
  deleteCategory: (id: number) => http.del(`/admin/categories/${id}`),

  coupons: (page: number) => http.get<Page<Coupon>>('/admin/coupons', { page, size: 20 }),
  createCoupon: (body: CouponRequest) => http.post<Coupon>('/admin/coupons', body),
  updateCoupon: (id: number, body: CouponRequest) => http.put<Coupon>(`/admin/coupons/${id}`, body),
  deactivateCoupon: (id: number) => http.del(`/admin/coupons/${id}`),

  vendors: (page: number, status?: VendorStatus) =>
    http.get<Page<Vendor>>('/admin/vendors', { page, size: 20, status }),
  approveVendor: (id: number) => http.post<Vendor>(`/admin/vendors/${id}/approve`),
  rejectVendor: (id: number, reason: string) =>
    http.post<Vendor>(`/admin/vendors/${id}/reject`, { reason }),
  suspendVendor: (id: number, reason: string) =>
    http.post<Vendor>(`/admin/vendors/${id}/suspend`, { reason }),

  users: (page: number, role?: UserRole, q?: string) =>
    http.get<Page<User>>('/admin/users', { page, size: 20, role, q }),
  setUserEnabled: (id: number, enabled: boolean) =>
    http.put<User>(`/admin/users/${id}/status`, { enabled }),

  payments: (page: number, status?: PaymentStatus) =>
    http.get<Page<Payment>>('/admin/payments', { page, size: 20, status }),
  refund: (orderId: number) => http.post<undefined>(`/admin/payments/orders/${orderId}/refund`),

  partners: (page: number, available?: boolean) =>
    http.get<Page<DeliveryPartner>>('/admin/delivery-partners', { page, size: 50, available }),
  createPartner: (body: CreateDeliveryPartnerRequest) =>
    http.post<DeliveryPartner>('/admin/delivery-partners', body),
  assignDelivery: (orderId: number, partnerId: number) =>
    http.post<Delivery>('/admin/deliveries', { orderId, partnerId }),
  deliveryForOrder: (orderId: number) => http.get<Delivery>(`/admin/deliveries/orders/${orderId}`),
};

/** Delivery partner endpoints. */
export const partnerApi = {
  deliveries: (page: number) =>
    http.get<Page<Delivery>>('/deliveries/me', { page, size: 20, sort: 'assignedAt,desc' }),
  updateStatus: (id: number, status: Delivery['status'], note?: string) =>
    http.put<Delivery>(`/deliveries/me/${id}/status`, { status, note }),
};

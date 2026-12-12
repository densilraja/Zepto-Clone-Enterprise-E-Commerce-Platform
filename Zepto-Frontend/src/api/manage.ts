import { http } from './http';
import type {
  DateRange,
  DailySales,
  Inventory,
  InventoryStatus,
  InventoryUpdateRequest,
  Order,
  OrderStatus,
  OrderSummary,
  Page,
  Product,
  ProductImage,
  ProductRequest,
  TopProduct,
  Vendor,
  VendorOverview,
} from './types';

/** Endpoints shared by vendors and admins for products, stock and orders (/manage). */
export const manageApi = {
  products: (page: number, q?: string) =>
    http.get<Page<Product>>('/manage/products', { page, size: 20, q, sort: 'name' }),
  createProduct: (body: ProductRequest) => http.post<Product>('/manage/products', body),
  updateProduct: (id: number, body: ProductRequest) =>
    http.put<Product>(`/manage/products/${id}`, body),
  deleteProduct: (id: number) => http.del(`/manage/products/${id}`),
  uploadImage: (productId: number, file: File) => {
    const form = new FormData();
    form.append('file', file);
    return http.post<ProductImage>(`/manage/products/${productId}/images`, form);
  },
  deleteImage: (productId: number, imageId: number) =>
    http.del(`/manage/products/${productId}/images/${imageId}`),

  inventory: (page: number, status?: InventoryStatus) =>
    http.get<Page<Inventory>>('/manage/inventory', { page, size: 20, status }),
  updateInventory: (productId: number, body: InventoryUpdateRequest) =>
    http.put<Inventory>(`/manage/inventory/products/${productId}`, body),

  orders: (page: number, status?: OrderStatus) =>
    http.get<Page<OrderSummary>>('/manage/orders', { page, size: 20, status }),
  order: (id: number) => http.get<Order>(`/manage/orders/${id}`),
  updateOrderStatus: (id: number, status: OrderStatus) =>
    http.put<Order>(`/manage/orders/${id}/status`, { status }),

  myVendor: () => http.get<Vendor>('/vendors/me'),
  vendorOverview: (range: DateRange) =>
    http.get<VendorOverview>('/vendors/me/analytics/overview', { ...range }),
  vendorSales: (range: DateRange) =>
    http.get<DailySales[]>('/vendors/me/analytics/sales', { ...range }),
  vendorTopProducts: (range: DateRange) =>
    http.get<TopProduct[]>('/vendors/me/analytics/top-products', { ...range }),
};

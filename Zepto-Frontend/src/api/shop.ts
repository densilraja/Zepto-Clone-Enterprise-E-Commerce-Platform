import { http } from './http';
import type {
  Address,
  AddressRequest,
  Cart,
  Category,
  Coupon,
  Delivery,
  Order,
  OrderSummary,
  Page,
  Payment,
  Product,
  ProductSearch,
  VerifyPaymentRequest,
} from './types';

/** Endpoints a shopper uses: catalogue, cart, checkout, orders and addresses. */
export const shopApi = {
  categories: () => http.get<Category[]>('/categories'),
  products: (search: ProductSearch) =>
    http.get<Page<Product>>('/products', { ...search, sort: search.sort ?? 'name' }),
  product: (id: number) => http.get<Product>(`/products/${id}`),

  cart: () => http.get<Cart>('/cart'),
  addToCart: (productId: number, quantity: number) =>
    http.post<Cart>('/cart/items', { productId, quantity }),
  setQuantity: (productId: number, quantity: number) =>
    http.put<Cart>(`/cart/items/${productId}`, { quantity }),
  removeFromCart: (productId: number) => http.del<Cart>(`/cart/items/${productId}`),
  clearCart: () => http.del<undefined>('/cart'),
  applyCoupon: (code: string) => http.post<Cart>('/cart/coupon', { code }),
  removeCoupon: () => http.del<Cart>('/cart/coupon'),
  coupons: () => http.get<Coupon[]>('/coupons'),

  addresses: () => http.get<Address[]>('/addresses'),
  createAddress: (body: AddressRequest) => http.post<Address>('/addresses', body),
  updateAddress: (id: number, body: AddressRequest) => http.put<Address>(`/addresses/${id}`, body),
  makeDefaultAddress: (id: number) => http.put<Address>(`/addresses/${id}/default`),
  deleteAddress: (id: number) => http.del(`/addresses/${id}`),

  placeOrder: (addressId: number, idempotencyKey: string, couponCode?: string) =>
    http.post<Order>('/orders', { addressId, couponCode }, { 'Idempotency-Key': idempotencyKey }),
  orders: (page: number) =>
    http.get<Page<OrderSummary>>('/orders', { page, size: 10, sort: 'createdAt,desc' }),
  order: (id: number) => http.get<Order>(`/orders/${id}`),
  cancelOrder: (id: number, reason?: string) =>
    http.post<Order>(`/orders/${id}/cancel`, { reason }),
  tracking: (id: number) => http.get<Delivery>(`/orders/${id}/tracking`),

  createPayment: (orderId: number) => http.post<Payment>('/payments', { orderId }),
  verifyPayment: (body: VerifyPaymentRequest) => http.post<Payment>('/payments/verify', body),
  paymentForOrder: (orderId: number) => http.get<Payment>(`/payments/orders/${orderId}`),
};

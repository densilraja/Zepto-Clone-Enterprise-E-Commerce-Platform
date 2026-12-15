/** Shapes of the backend's /api/v1 requests and responses. Money is a JSON number in rupees. */

export type UserRole = 'ADMIN' | 'USER' | 'VENDOR' | 'DELIVERY_PARTNER';
export type OrderStatus =
  | 'PENDING_PAYMENT'
  | 'PAYMENT_SUCCESS'
  | 'PAYMENT_FAILED'
  | 'CONFIRMED'
  | 'PACKED'
  | 'OUT_FOR_DELIVERY'
  | 'DELIVERED'
  | 'CANCELLED'
  | 'REFUNDED';
export type PaymentStatus = 'CREATED' | 'SUCCESS' | 'FAILED' | 'REFUND_PENDING' | 'REFUNDED';
export type DeliveryStatus = 'ASSIGNED' | 'PICKED_UP' | 'DELIVERED' | 'CANCELLED';
export type InventoryStatus = 'IN_STOCK' | 'LOW_STOCK' | 'OUT_OF_STOCK';
export type DiscountType = 'PERCENTAGE' | 'FIXED';
export type VendorStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';
export type BusinessType = 'GROCERY' | 'RESTAURANT' | 'BAKERY' | 'PHARMACY' | 'DAIRY' | 'OTHER';
export type AddressType = 'HOME' | 'OFFICE' | 'OTHER';

export const BUSINESS_TYPES: readonly BusinessType[] = [
  'GROCERY',
  'RESTAURANT',
  'BAKERY',
  'PHARMACY',
  'DAIRY',
  'OTHER',
];
export const ORDER_STATUSES: readonly OrderStatus[] = [
  'PENDING_PAYMENT',
  'PAYMENT_SUCCESS',
  'PAYMENT_FAILED',
  'CONFIRMED',
  'PACKED',
  'OUT_FOR_DELIVERY',
  'DELIVERED',
  'CANCELLED',
  'REFUNDED',
];

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface FieldErrorDetail {
  field: string;
  message: string;
}

/** RFC 9457 problem details returned for every error. */
export interface Problem {
  type?: string;
  title?: string;
  status: number;
  detail?: string;
  instance?: string;
  errorCode?: string;
  traceId?: string;
  errors?: FieldErrorDetail[];
}

export interface User {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  phone?: string;
  role: UserRole;
  enabled: boolean;
  createdAt?: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: User;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  password: string;
}

export interface VendorRegisterRequest extends RegisterRequest {
  shopName: string;
  gstNumber: string;
  panNumber: string;
  businessType: BusinessType;
}

export interface Category {
  id: number;
  name: string;
  description?: string;
  imageUrl?: string;
  active: boolean;
}

export interface CategoryRequest {
  name: string;
  description?: string;
  imageUrl: string;
  active: boolean;
}

export interface ProductImage {
  id: number;
  url: string;
  sortOrder: number;
}

export interface Product {
  id: number;
  name: string;
  description?: string;
  price: number;
  discountPrice?: number;
  effectivePrice: number;
  brand?: string;
  unit?: string;
  active: boolean;
  categoryId: number;
  categoryName: string;
  vendorId?: number;
  vendorName?: string;
  images: ProductImage[];
  availableQuantity: number;
  inStock: boolean;
}

export interface ProductRequest {
  name: string;
  description?: string;
  price: number;
  discountPrice?: number;
  brand?: string;
  unit?: string;
  categoryId: number;
  active: boolean;
}

export interface ProductSearch {
  q?: string;
  categoryId?: number;
  inStock?: boolean;
  page?: number;
  size?: number;
  sort?: string;
}

export interface CartItem {
  productId: number;
  productName: string;
  imageUrl?: string;
  unit?: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
  available: boolean;
}

export interface Cart {
  items: CartItem[];
  totalItems: number;
  subtotal: number;
  couponCode?: string;
  couponMessage?: string;
  discount: number;
  total: number;
}

export interface Address {
  id: number;
  fullName: string;
  phoneNumber: string;
  houseNumber: string;
  street: string;
  landmark?: string;
  city: string;
  state: string;
  pincode: string;
  addressType: AddressType;
  defaultAddress: boolean;
  latitude?: number;
  longitude?: number;
}

export type AddressRequest = Omit<Address, 'id'>;

export interface Coupon {
  id: number;
  code: string;
  description?: string;
  discountType: DiscountType;
  discountValue: number;
  minimumOrderAmount: number;
  maximumDiscount?: number;
  expiresAt: string;
  active: boolean;
  perUserLimit: number;
  totalUsageLimit?: number;
  timesUsed: number;
}

export interface CouponRequest {
  code: string;
  description?: string;
  discountType: DiscountType;
  discountValue: number;
  minimumOrderAmount: number;
  maximumDiscount?: number;
  expiresAt: string;
  perUserLimit?: number;
  totalUsageLimit?: number;
  active: boolean;
}

export interface OrderItem {
  productId: number;
  productName: string;
  quantity: number;
  price: number;
  totalPrice: number;
}

export interface OrderSummary {
  id: number;
  orderNumber: string;
  status: OrderStatus;
  totalAmount: number;
  placedAt: string;
}

export interface Order extends OrderSummary {
  items: OrderItem[];
  subtotal: number;
  discountAmount: number;
  couponCode?: string;
  recipientName: string;
  deliveryAddress: string;
  contactNumber: string;
  deliveryLatitude?: number;
  deliveryLongitude?: number;
  paymentDueAt?: string;
  cancelledAt?: string;
  cancellationReason?: string;
  deliveredAt?: string;
}

export interface Payment {
  id: number;
  orderId: number;
  orderNumber: string;
  razorpayOrderId?: string;
  razorpayPaymentId?: string;
  razorpayKeyId?: string;
  amount: number;
  currency: string;
  status: PaymentStatus;
  method?: string;
  failureReason?: string;
  paidAt?: string;
}

export interface VerifyPaymentRequest {
  razorpayOrderId: string;
  razorpayPaymentId: string;
  razorpaySignature: string;
}

export interface TrackingEvent {
  status: DeliveryStatus;
  note?: string;
  recordedAt: string;
}

export interface Delivery {
  id: number;
  orderId: number;
  orderNumber: string;
  deliveryAddress: string;
  partnerName: string;
  partnerPhone?: string;
  status: DeliveryStatus;
  assignedAt: string;
  pickedUpAt?: string;
  deliveredAt?: string;
  events: TrackingEvent[];
}

export interface DeliveryPartner {
  id: number;
  userId: number;
  name: string;
  phone: string;
  vehicleNumber?: string;
  available: boolean;
}

export interface CreateDeliveryPartnerRequest extends RegisterRequest {
  vehicleNumber: string;
}

export interface Inventory {
  id: number;
  productId: number;
  productName: string;
  totalQuantity: number;
  reservedQuantity: number;
  availableQuantity: number;
  lowStockThreshold: number;
  warehouse?: string;
  status: InventoryStatus;
}

export interface InventoryUpdateRequest {
  totalQuantity: number;
  lowStockThreshold: number;
  warehouse: string;
}

export interface Vendor {
  id: number;
  shopName: string;
  gstNumber: string;
  panNumber: string;
  businessType: BusinessType;
  status: VendorStatus;
  rejectionReason?: string;
  ownerName: string;
  email: string;
  phone?: string;
  approvedAt?: string;
  createdAt: string;
}

export interface SalesSummary {
  revenue: number;
  orders: number;
  averageOrderValue: number;
  unitsSold: number;
}

export interface StatusCount {
  status: OrderStatus;
  count: number;
}

export interface AdminOverview {
  sales: SalesSummary;
  customers: number;
  pendingVendors: number;
  lowStockProducts: number;
  outOfStockProducts: number;
  ordersByStatus: StatusCount[];
}

export interface VendorOverview {
  sales: SalesSummary;
  lowStockProducts: number;
  outOfStockProducts: number;
  ordersByStatus: StatusCount[];
}

export interface DailySales {
  date: string;
  revenue: number;
  orders: number;
}

export interface TopProduct {
  productId: number;
  productName: string;
  unitsSold: number;
  revenue: number;
}

export interface DateRange {
  from?: string;
  to?: string;
}

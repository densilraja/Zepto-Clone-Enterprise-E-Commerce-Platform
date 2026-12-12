import type {
  Address,
  AuthResponse,
  Cart,
  Category,
  Coupon,
  Delivery,
  Inventory,
  Order,
  Page,
  Payment,
  Product,
  User,
  UserRole,
  Vendor,
} from '@/api/types';

/** Builds a page response around a list. */
export function page<T>(content: T[], overrides: Partial<Page<T>> = {}): Page<T> {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: 1,
    first: true,
    last: true,
    ...overrides,
  };
}

export function user(role: UserRole = 'USER', overrides: Partial<User> = {}): User {
  return {
    id: 1,
    firstName: 'Asha',
    lastName: 'Rao',
    email: 'asha@example.com',
    phone: '9876543210',
    role,
    enabled: true,
    createdAt: '2026-01-01T00:00:00Z',
    ...overrides,
  };
}

export function auth(role: UserRole = 'USER'): AuthResponse {
  return { accessToken: `token-${role}`, tokenType: 'Bearer', expiresIn: 900, user: user(role) };
}

export const category: Category = {
  id: 1,
  name: 'Fruits',
  imageUrl: 'https://cdn.example.com/fruits.png',
  active: true,
};

export function product(overrides: Partial<Product> = {}): Product {
  return {
    id: 10,
    name: 'Banana',
    description: 'Fresh bananas',
    price: 60,
    discountPrice: 50,
    effectivePrice: 50,
    brand: 'Farm',
    unit: '1 dozen',
    active: true,
    categoryId: 1,
    categoryName: 'Fruits',
    vendorId: 3,
    vendorName: 'Fresh Mart',
    images: [{ id: 1, url: '/img/banana.jpg', sortOrder: 0 }],
    availableQuantity: 8,
    inStock: true,
    ...overrides,
  };
}

export function cart(overrides: Partial<Cart> = {}): Cart {
  return {
    items: [
      {
        productId: 10,
        productName: 'Banana',
        unit: '1 dozen',
        unitPrice: 50,
        quantity: 2,
        lineTotal: 100,
        available: true,
      },
    ],
    totalItems: 2,
    subtotal: 100,
    discount: 0,
    total: 100,
    ...overrides,
  };
}

export const emptyCart: Cart = { items: [], totalItems: 0, subtotal: 0, discount: 0, total: 0 };

export const address: Address = {
  id: 5,
  fullName: 'Asha Rao',
  phoneNumber: '9876543210',
  houseNumber: '12B',
  street: 'MG Road',
  city: 'Bengaluru',
  state: 'Karnataka',
  pincode: '560001',
  addressType: 'HOME',
  defaultAddress: true,
};

export function order(overrides: Partial<Order> = {}): Order {
  return {
    id: 100,
    orderNumber: '01HZX',
    status: 'PENDING_PAYMENT',
    totalAmount: 100,
    placedAt: '2026-12-01T10:00:00Z',
    items: [{ productId: 10, productName: 'Banana', quantity: 2, price: 50, totalPrice: 100 }],
    subtotal: 100,
    discountAmount: 0,
    recipientName: 'Asha Rao',
    deliveryAddress: '12B, MG Road, Bengaluru',
    contactNumber: '9876543210',
    paymentDueAt: '2026-12-01T10:15:00Z',
    ...overrides,
  };
}

export function payment(overrides: Partial<Payment> = {}): Payment {
  return {
    id: 7,
    orderId: 100,
    orderNumber: '01HZX',
    razorpayOrderId: 'order_abc',
    razorpayKeyId: 'rzp_test_key',
    amount: 100,
    currency: 'INR',
    status: 'CREATED',
    ...overrides,
  };
}

export function delivery(overrides: Partial<Delivery> = {}): Delivery {
  return {
    id: 9,
    orderId: 100,
    orderNumber: '01HZX',
    deliveryAddress: '12B, MG Road, Bengaluru',
    partnerName: 'Ravi K',
    partnerPhone: '9123456780',
    status: 'ASSIGNED',
    assignedAt: '2026-12-01T11:00:00Z',
    events: [{ status: 'ASSIGNED', recordedAt: '2026-12-01T11:00:00Z' }],
    ...overrides,
  };
}

export function vendor(overrides: Partial<Vendor> = {}): Vendor {
  return {
    id: 3,
    shopName: 'Fresh Mart',
    gstNumber: '29ABCDE1234F1Z5',
    panNumber: 'ABCDE1234F',
    businessType: 'GROCERY',
    status: 'PENDING',
    ownerName: 'Vik Shah',
    email: 'vik@example.com',
    createdAt: '2026-11-01T00:00:00Z',
    ...overrides,
  };
}

export function coupon(overrides: Partial<Coupon> = {}): Coupon {
  return {
    id: 4,
    code: 'SAVE10',
    description: '10% off',
    discountType: 'PERCENTAGE',
    discountValue: 10,
    minimumOrderAmount: 100,
    active: true,
    perUserLimit: 1,
    timesUsed: 3,
    expiresAt: '2027-01-01T00:00:00Z',
    ...overrides,
  };
}

export function inventory(overrides: Partial<Inventory> = {}): Inventory {
  return {
    id: 11,
    productId: 10,
    productName: 'Banana',
    totalQuantity: 10,
    reservedQuantity: 2,
    availableQuantity: 8,
    lowStockThreshold: 5,
    warehouse: 'BLR-1',
    status: 'IN_STOCK',
    ...overrides,
  };
}

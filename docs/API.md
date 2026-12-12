# API guide

The backend exposes a JSON REST API under **`/api/v1`**. The full, always-current contract is the
OpenAPI document generated from the code:

- Swagger UI: `/swagger-ui.html`, OpenAPI JSON: `/v3/api-docs`
- Public in the `dev` profile; admin-only elsewhere unless `API_DOCS_PUBLIC=true`.

## Conventions

| Topic | Rule |
| --- | --- |
| Auth | `Authorization: Bearer <access token>` from login, register or refresh. The refresh token travels only in the `zepto_refresh` HttpOnly cookie. |
| Money | JSON numbers in rupees with two decimals, for example `449.00`. |
| Time | ISO-8601 UTC instants (`2026-12-12T10:15:30Z`); report ranges use dates (`from=2026-12-01&to=2026-12-31`, at most 366 days). |
| Paging | `page` (0-based), `size` (max 100), `sort=field,asc|desc`. Responses: `{ content, page, size, totalElements, totalPages, first, last }`. |
| Errors | RFC 9457 problem documents with a stable `errorCode`; see [ERROR_CODES.md](ERROR_CODES.md). |
| Idempotency | `POST /orders` accepts `Idempotency-Key` (up to 100 characters). Repeating a request with the same key returns the first response. |
| Tracing | Every response has `X-Request-Id`; send your own to correlate logs. |
| Rate limits | See [SECURITY_MODEL.md](SECURITY_MODEL.md#abuse-protection). Limited calls return 429 with `Retry-After`. |
| Null fields | Omitted from responses. Unknown request fields are ignored. |

## Typical flow

```bash
# Register (or log in) and keep the refresh cookie
curl -c jar -H 'Content-Type: application/json' \
  -d '{"firstName":"Asha","lastName":"Rao","email":"asha@example.com","phone":"9876543210","password":"Shopper@123"}' \
  http://localhost:8080/api/v1/auth/register
TOKEN=...   # accessToken from the response

curl -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":2}' http://localhost:8080/api/v1/cart/items

curl -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $(uuidgen)" -d '{"addressId":1}' http://localhost:8080/api/v1/orders

curl -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"orderId":1}' http://localhost:8080/api/v1/payments   # then open Razorpay Checkout

# New access token when the old one expires
curl -b jar -c jar -X POST http://localhost:8080/api/v1/auth/refresh
```

## Endpoints

"Customer" is the `USER` role. Admins can also call every `/manage` endpoint for all vendors.

| Method | Path | Who | What |
| --- | --- | --- | --- |
| GET | `/addresses` | Customer | List my addresses |
| POST | `/addresses` | Customer | Add an address |
| GET | `/addresses/{addressId}` | Customer | Get one of my addresses |
| PUT | `/addresses/{addressId}` | Customer | Update an address |
| DELETE | `/addresses/{addressId}` | Customer | Delete an address |
| PUT | `/addresses/{addressId}/default` | Customer | Make an address my default |
| GET | `/admin/analytics/overview` | Admin | Revenue, orders, customers, pending vendors and stock alerts |
| GET | `/admin/analytics/sales` | Admin | Revenue per day |
| GET | `/admin/analytics/top-products` | Admin | Best-selling products by units |
| GET | `/admin/categories` | Admin | List all categories |
| POST | `/admin/categories` | Admin | Create a category |
| PUT | `/admin/categories/{categoryId}` | Admin | Update a category |
| DELETE | `/admin/categories/{categoryId}` | Admin | Delete a category (soft delete) |
| GET | `/admin/coupons` | Admin | List coupons |
| POST | `/admin/coupons` | Admin | Create a coupon |
| GET | `/admin/coupons/{couponId}` | Admin | Get a coupon |
| PUT | `/admin/coupons/{couponId}` | Admin | Update a coupon |
| DELETE | `/admin/coupons/{couponId}` | Admin | Deactivate a coupon |
| POST | `/admin/deliveries` | Admin | Assign a packed order to an available partner |
| GET | `/admin/deliveries/orders/{orderId}` | Admin | Get the delivery of an order |
| POST | `/admin/delivery-partners` | Admin | Onboard a delivery partner |
| GET | `/admin/delivery-partners` | Admin | List delivery partners |
| GET | `/admin/payments` | Admin | List payments |
| POST | `/admin/payments/orders/{orderId}/refund` | Admin | Retry the refund of a cancelled order |
| GET | `/admin/users` | Admin | Search accounts |
| GET | `/admin/users/{userId}` | Admin | Get an account |
| PUT | `/admin/users/{userId}/status` | Admin | Enable or disable an account |
| GET | `/admin/vendors` | Admin | List vendors |
| GET | `/admin/vendors/{vendorId}` | Admin | Get a vendor |
| DELETE | `/admin/vendors/{vendorId}` | Admin | Delete a vendor (soft delete) |
| POST | `/admin/vendors/{vendorId}/approve` | Admin | Approve a vendor |
| POST | `/admin/vendors/{vendorId}/reject` | Admin | Reject a vendor |
| POST | `/admin/vendors/{vendorId}/suspend` | Admin | Suspend a vendor |
| POST | `/auth/login` | Public | Log in with email and password |
| POST | `/auth/logout` | Public | Log out and revoke the refresh token |
| POST | `/auth/refresh` | Public | Get a new access token using the refresh cookie |
| POST | `/auth/register` | Public | Register a customer account |
| GET | `/cart` | Customer | Get my cart |
| DELETE | `/cart` | Customer | Empty my cart |
| POST | `/cart/coupon` | Customer | Apply a coupon to my cart |
| DELETE | `/cart/coupon` | Customer | Remove the coupon from my cart |
| POST | `/cart/items` | Customer | Add a product to my cart |
| PUT | `/cart/items/{productId}` | Customer | Change the quantity of a product in my cart |
| DELETE | `/cart/items/{productId}` | Customer | Remove a product from my cart |
| GET | `/categories` | Public | List categories |
| GET | `/categories/{categoryId}` | Public | Get a category |
| GET | `/coupons` | Customer | List available coupons |
| GET | `/deliveries/me` | Delivery partner | List my deliveries |
| PUT | `/deliveries/me/{deliveryId}/status` | Delivery partner | Mark a delivery picked up or delivered |
| GET | `/manage/inventory` | Vendor, Admin | List inventory |
| GET | `/manage/inventory/products/{productId}` | Vendor, Admin | Get the inventory of a product |
| PUT | `/manage/inventory/products/{productId}` | Vendor, Admin | Set the stock of a product |
| GET | `/manage/orders` | Vendor, Admin | List orders |
| GET | `/manage/orders/{orderId}` | Vendor, Admin | Get an order |
| PUT | `/manage/orders/{orderId}/status` | Vendor, Admin | Update the status of an order |
| GET | `/manage/products` | Vendor, Admin | List products I can manage |
| POST | `/manage/products` | Vendor, Admin | Create a product |
| GET | `/manage/products/{productId}` | Vendor, Admin | Get a product I can manage |
| PUT | `/manage/products/{productId}` | Vendor, Admin | Update a product |
| DELETE | `/manage/products/{productId}` | Vendor, Admin | Delete a product (soft delete) |
| POST | `/manage/products/{productId}/images` | Vendor, Admin | Upload a product image (JPEG, PNG or WebP) |
| DELETE | `/manage/products/{productId}/images/{imageId}` | Vendor, Admin | Delete a product image |
| POST | `/orders` | Customer | Place an order from my cart |
| GET | `/orders` | Customer | List my orders |
| GET | `/orders/{orderId}` | Customer | Get one of my orders |
| POST | `/orders/{orderId}/cancel` | Customer | Cancel one of my orders |
| GET | `/orders/{orderId}/tracking` | Customer | Track the delivery of one of my orders |
| POST | `/payments` | Customer | Start payment of my order |
| GET | `/payments/orders/{orderId}` | Customer | Get the payment of my order |
| POST | `/payments/verify` | Customer | Verify a Razorpay Checkout payment |
| POST | `/payments/webhook` | Public | Receive a Razorpay webhook |
| GET | `/products` | Public | Search products |
| GET | `/products/{productId}` | Public | Get a product |
| GET | `/users/me` | Signed in | Get my profile |
| PUT | `/users/me` | Signed in | Update my profile |
| PUT | `/users/me/password` | Signed in | Change my password |
| GET | `/vendors/me` | Vendor | Get my vendor profile |
| GET | `/vendors/me/analytics/overview` | Vendor | My revenue, orders and stock alerts |
| GET | `/vendors/me/analytics/sales` | Vendor | My revenue per day |
| GET | `/vendors/me/analytics/top-products` | Vendor | My best-selling products |
| POST | `/vendors/register` | Public | Register as a vendor (pending admin approval) |

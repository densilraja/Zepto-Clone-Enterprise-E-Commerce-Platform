# Error codes

Every error response is an [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem document
with `Content-Type: application/problem+json`:

```json
{
  "type": "https://zepto.example.com/problems/insufficient-stock",
  "title": "Insufficient stock",
  "status": 422,
  "detail": "Only 2 left of Alphonso Mango",
  "instance": "/api/v1/orders",
  "errorCode": "INSUFFICIENT_STOCK",
  "timestamp": "2026-12-12T10:15:30Z",
  "traceId": "7f0c2d1e-..."
}
```

- `errorCode` is stable: clients may switch on it, and a released code never changes meaning.
- `detail` is safe to show to users. Internal details are only in the server log under `traceId`.
- `VALIDATION_FAILED` adds `errors`: a list of `{ "field", "message", "rejectedValue" }`.
- `RATE_LIMITED` adds a `Retry-After` header.

| Code | HTTP | Title | When |
| --- | --- | --- | --- |
| `VALIDATION_FAILED` | 400 | Validation failed | Request body or parameters failed Bean Validation. |
| `MALFORMED_REQUEST` | 400 | Malformed request | Request body is not valid JSON or has the wrong shape. |
| `TYPE_MISMATCH` | 400 | Invalid parameter | A path or query parameter has the wrong type. |
| `MISSING_PARAMETER` | 400 | Missing parameter | A required request parameter or header is missing. |
| `INVALID_FILE` | 400 | Invalid file | An uploaded file is empty, too large or not an allowed image type. |
| `UNAUTHORIZED` | 401 | Authentication required | No valid access token was sent, or it is expired or tampered with. |
| `INVALID_CREDENTIALS` | 401 | Invalid credentials | Email or password is wrong. The message never says which. |
| `INVALID_REFRESH_TOKEN` | 401 | Invalid refresh token | The refresh token is unknown, expired, revoked or was reused. |
| `ACCESS_DENIED` | 403 | Access denied | The caller is authenticated but lacks the role for this operation. |
| `ACCOUNT_DISABLED` | 403 | Account disabled | The account is disabled by an administrator. |
| `VENDOR_NOT_APPROVED` | 403 | Vendor not approved | The vendor account has not been approved, or was rejected or suspended. |
| `RESOURCE_NOT_FOUND` | 404 | Resource not found | The resource does not exist or does not belong to the caller. |
| `METHOD_NOT_ALLOWED` | 405 | Method not allowed | The HTTP method is not supported on this path. |
| `RESOURCE_ALREADY_EXISTS` | 409 | Resource already exists | A resource with the same unique key already exists. |
| `CONCURRENT_MODIFICATION` | 409 | Concurrent modification | The resource was changed by someone else; reload and retry. |
| `IDEMPOTENCY_KEY_REUSED` | 409 | Idempotency key reused | The same Idempotency-Key was reused for a different request. |
| `ACCOUNT_LOCKED` | 423 | Account locked | The account is temporarily locked after repeated failed logins. |
| `BUSINESS_RULE_VIOLATION` | 422 | Business rule violation | A business rule was violated. |
| `INVALID_STATE_TRANSITION` | 422 | Invalid state transition | The order status change is not allowed from the current status. |
| `INSUFFICIENT_STOCK` | 422 | Insufficient stock | Not enough available stock for a product. |
| `CART_EMPTY` | 422 | Cart is empty | The cart has no items. |
| `PRODUCT_UNAVAILABLE` | 422 | Product unavailable | The product is inactive or deleted and cannot be bought. |
| `COUPON_NOT_APPLICABLE` | 422 | Coupon not applicable | The coupon is unknown, expired, inactive, used up or below its minimum order amount. |
| `PAYMENT_VERIFICATION_FAILED` | 422 | Payment verification failed | The payment signature did not match. |
| `INVALID_WEBHOOK_SIGNATURE` | 400 | Invalid webhook signature | The webhook signature did not match. |
| `RATE_LIMITED` | 429 | Too many requests | Too many requests from this client; retry later. |
| `PAYMENT_GATEWAY_ERROR` | 502 | Payment gateway error | The payment gateway failed or timed out. |
| `STORAGE_ERROR` | 500 | Storage error | File storage failed. |
| `INTERNAL_ERROR` | 500 | Internal server error | Unexpected server error. Details are only in the server log, under the trace id. |

The source of truth is `com.zepto.common.exception.ErrorCode`; add a row here when adding a code.

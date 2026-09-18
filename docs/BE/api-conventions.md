# LAK API Conventions

## Request tracing

- Client có thể gửi `X-Request-Id` gồm 1–64 ký tự chữ, số, `.`, `_` hoặc `-`.
- Backend giữ request ID hợp lệ hoặc sinh UUID mới, trả lại trong header `X-Request-Id` và đặt vào MDC dưới tên `request_id`.
- Giá trị không hợp lệ không được đưa vào log để tránh log injection.

## Error response

Mọi lỗi API dùng một envelope ổn định:

```json
{
  "timestamp": "2026-09-15T02:00:00Z",
  "status": 409,
  "code": "SEAT_HOLD_CONFLICT",
  "message": "One or more seats are no longer available",
  "path": "/api/seat-holds",
  "requestId": "19c39531-5e53-4806-9651-2b86eff7979e",
  "violations": []
}
```

`message` là nội dung an toàn cho client. Response không chứa exception, stack trace, SQL, secret hoặc dữ liệu nhạy cảm.

| HTTP | Nhóm lỗi |
|---:|---|
| `400` | Request sai cú pháp, sai kiểu hoặc Bean Validation |
| `401` | Chưa xác thực hoặc credential hết hiệu lực |
| `403` | Sai role hoặc cinema scope |
| `409` | Tranh chấp tài nguyên hoặc request idempotent đang xử lý |
| `410` | Hold/booking đã hết hạn |
| `422` | Vi phạm business rule |
| `429` | Rate limit |

## Pagination, sorting và filter

- Query dùng zero-based `page`, `size` mặc định 20 và tối đa 100.
- Sort dùng `sort=<field>,asc|desc`; endpoint phải allowlist field, không chuyển trực tiếp tên cột từ client vào query.
- Filter dùng tên nghiệp vụ rõ ràng; thời gian dùng ISO-8601 UTC, khoảng thời gian dùng cặp `from`/`to` và quy định inclusive/exclusive trong contract endpoint.
- Response phân trang dùng `content`, `page`, `size`, `totalElements`, `totalPages`.

## Idempotency

- API giữ ghế, checkout và refund nhận header `Idempotency-Key`; webhook dùng thêm provider event ID đã xác minh.
- Key là chuỗi opaque 16–128 ký tự và được scope theo `(actor, operation, key)`. Actor webhook là payment provider đã xác thực.
- Backend lưu hash của method, canonical path và payload chuẩn hóa. Cùng key/cùng payload replay nguyên status và response đã lưu; cùng key/khác payload trả `409 IDEMPOTENCY_KEY_REUSED`.
- Với hai request giống nhau chạy đồng thời, chỉ một request thực thi. Request còn lại chờ có giới hạn để replay; nếu request đầu vẫn chạy thì trả `409 REQUEST_IN_PROGRESS` kèm hướng dẫn retry.
- Record idempotency được ghi cùng transaction nghiệp vụ trong PostgreSQL. TTL phải dài hơn cửa sổ retry của operation; provider event ID của payment tuân thủ retention/audit riêng và không phụ thuộc TTL này.
- Không dùng Redis làm nguồn quyết định idempotency.

## Authentication session contract

- `POST /api/auth/register` và `POST /api/auth/login` nhận JSON với thông tin tài khoản,
  trả `{ accessToken, user }`, và chỉ ghi refresh token vào cookie `HttpOnly`.
- `POST /api/auth/refresh` và `POST /api/auth/logout` dùng refresh-cookie, bắt buộc header
  `X-CSRF-Token` phải khớp cookie CSRF không `HttpOnly`. `GET /api/auth/csrf` khởi tạo lại cookie này.
- Access JWT sống ngắn, chỉ dùng header `Authorization: Bearer <token>` và không được lưu trong
  persistent browser storage. Refresh token quay vòng sau mỗi refresh; reuse token cũ thu hồi các
  refresh token đang hoạt động của account.
- `GET /api/auth/session` yêu cầu access JWT hợp lệ và trả user/roles authoritative để frontend
  dựng session. Browser CORS chỉ chấp nhận configured origins và credentials.
- `POST /api/auth/forgot-password` luôn trả `204` để không tiết lộ email tồn tại. Reset token là
  opaque token một lần, có hạn, chỉ lưu hash và được gửi qua transactional outbox.
## Home banners

| Method | Path | Quyền | Mục đích |
| --- | --- | --- | --- |
| `GET` | `/api/home/banners` | Công khai | Banner đang hiển thị, tối đa 4 |
| `GET` | `/api/admin/banners` | `SUPER_ADMIN` | Danh sách chưa lưu trữ |
| `POST` | `/api/admin/banners` | `SUPER_ADMIN` | Tạo banner |
| `PUT` | `/api/admin/banners/{id}` | `SUPER_ADMIN` | Sửa với `version` để tránh ghi đè |
| `DELETE` | `/api/admin/banners/{id}` | `SUPER_ADMIN` | Lưu trữ mềm |
| `PUT` | `/api/admin/banners/order` | `SUPER_ADMIN` | Đổi thứ tự toàn bộ banner đang quản lý |

Payload tạo/sửa: `movieId` (UUID hoặc `null` với banner ảnh độc lập), `imageUrl`, `altText` (bắt buộc khi không gắn phim, tối đa 255 ký tự), `mediaType` (`IMAGE`/`VIDEO`), `status` (`DRAFT`/`PUBLISHED`), `sortOrder`, `startsAt`, `endsAt`, `version`. Video luôn cần `movieId`; ảnh không gắn phim không có URL dẫn. Thời gian theo ISO 8601 UTC; `null` nghĩa là không giới hạn. API đổi thứ tự nhận `{ "orderedIds": ["uuid", "..."] }` và yêu cầu đủ mỗi banner chưa lưu trữ đúng một lần. Lỗi nghiệp vụ dùng `BANNER_INVALID`, `BANNER_IMAGE_INVALID`, `BANNER_MOVIE_INVALID`, `BANNER_TRAILER_REQUIRED`, `BANNER_TRAILER_INVALID`, `BANNER_ORDER_INVALID`; ghi đè phiên bản trả `BANNER_VERSION_CONFLICT` (409).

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
## Voucher và audit/reporting mở rộng

- Voucher admin (SUPER_ADMIN): GET/POST `/api/admin/vouchers`, GET/PUT `/api/admin/vouchers/{id}`, PUT `/api/admin/vouchers/{id}/status`. Write DTO gồm code/type/value/minimum/cap/window/quota/movieIds/cinemaIds/version, không usageCount. Status chỉ ACTIVE/INACTIVE; list `PageResponse`, size mặc định 20/max 100; sort allowlist. Code unique sau trim/uppercase. Conflict version 409 `VOUCHER_VERSION_CONFLICT`; sửa điều kiện mã đã dùng 422 `VOUCHER_RULES_IMMUTABLE`.
- CUSTOMER POST `/api/bookings/voucher-preview` nhận `{holdId,voucherCode}`, trả `{voucherCode,subtotal,discountAmount,serviceFee,totalAmount,serverNow}`. Không reserve quota; giữ lỗi ownership/expiry của hold. Mã sai/scope/window/minimum 422 `VOUCHER_NOT_APPLICABLE`; quota theo lỗi hiện có. Rate limit preview 20/phút/actor, export 5/phút/actor; Redis unavailable trả 503 thay vì bỏ kiểm tra.
- Audit list/detail dự kiến ở `/api/admin/audit-logs[/{id}]`, filter UTC `[from,to)` tối đa 31 ngày, cinema/action/actor/entity/requestId, `(createdAt DESC,id DESC)` và page/size như trên. Scope backend, không dùng actor filter để cấp quyền; UNKNOWN/GLOBAL chỉ SUPER_ADMIN, CINEMA theo assignment.
- Reports P1 dự kiến: `/api/admin/reports/breakdown` group DAY/MOVIE/CINEMA/SHOWTIME, `/api/admin/reports/vouchers`; from/to là ngày Việt Nam bao gồm hai đầu, tối đa 366 ngày, optional cinema/movie/voucher filter. Giữ summary API hiện hữu. Totals/asOf và page cùng snapshot; net = SUCCESS theo paidAt trừ REFUNDED theo refundedAt, cho phép net âm. Booking/ghế là bán gộp; occupancy theo giờ bắt đầu suất. Voucher discountPaid theo payment SUCCESS và discount snapshot; redemption/restoration dùng mốc riêng, không gọi ROI.
- CSV P1 dự kiến `/api/admin/reports/export?report=BREAKDOWN|VOUCHERS` và `/api/admin/audit-logs/export`: toàn filter, tối đa 10.000 dòng, quá giới hạn 422 `EXPORT_LIMIT_EXCEEDED` trước download. UTF-8 BOM/escaping đúng, text formula được vô hiệu, tiền âm giữ kiểu số; không raw metadata/PII. Audit xuất thành công nghĩa là server tạo dữ liệu xong, không chứng minh browser đã nhận.

## Media upload qua backend

SUPER_ADMIN gửi multipart field `file` tới `POST /api/admin/media/uploads`, nhận `{secureUrl}`. Server kiểm tra byte count và chữ ký JPEG/PNG/WebP/MP4/WebM (3 MiB), gửi byte thật và allowed_formats đã ký tới provider; provider phải decode đúng định dạng. Filename khách không gửi tới provider/audit. Lỗi tệp `422 INVALID_MEDIA_UPLOAD`, chưa cấu hình `422 MEDIA_UPLOAD_DISABLED`, multipart quá giới hạn `413 MEDIA_UPLOAD_TOO_LARGE`, lỗi provider `503 MEDIA_STORAGE_UNAVAILABLE`; không đưa provider body/key/signature ra response/log. Client cần gửi FormData cùng access token, để browser đặt multipart boundary. Legacy `/api/admin/media/signatures` chỉ opt-in local bằng CLOUDINARY_DIRECT_UPLOAD_ENABLED; production cấm bật, mặc định trả `422 DIRECT_MEDIA_UPLOAD_DISABLED`. Thay đổi contract được cập nhật cùng adminApi frontend.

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

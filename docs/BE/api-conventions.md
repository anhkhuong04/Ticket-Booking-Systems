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

### Voucher administration API

Every route below requires `SUPER_ADMIN`; missing authentication returns 401 and another role returns 403. Identifiers are UUIDs, money is integer VND, and timestamps are ISO-8601 UTC instants.

| Method | Route | Request | Response |
|---|---|---|---|
| `GET` | `/api/admin/vouchers` | Query filters below | `PageResponse<VoucherAdminView>` |
| `GET` | `/api/admin/vouchers/{id}` | — | `VoucherAdminView` |
| `POST` | `/api/admin/vouchers` | `VoucherWriteRequest` | `VoucherAdminView` |
| `PUT` | `/api/admin/vouchers/{id}` | `VoucherWriteRequest` | `VoucherAdminView` |
| `PUT` | `/api/admin/vouchers/{id}/status` | `{ "version": 0, "status": "INACTIVE" }` | `VoucherAdminView` |

`VoucherWriteRequest` has `code`, `discountType` (`FIXED` or `PERCENT`), `discountValue`, `minOrderAmount`, nullable `maxDiscountAmount`, nullable `startsAt`/`endsAt`, nullable `usageLimit`/`perUserLimit`, `status` (`ACTIVE` or `INACTIVE`), `movieIds`, `cinemaIds`, and `version`. A null limit means unlimited; an empty scope array means all movies or cinemas. Each scope array accepts at most 50 distinct IDs. `version` is 0 or omitted on creation and required on update. `VoucherAdminView` adds server-owned `id`, `usageCount`, `hasRedemptions`, `createdAt`, and `updatedAt`; clients cannot set usage count. `code` is trimmed and uppercased at creation and remains immutable. A percentage is 1–100; fixed amount is positive, minimum is nonnegative, percentage cap is positive or null, quotas are positive or null, and `endsAt` must follow `startsAt` when both are set.

After any redemption, including a restored one, only status and an increased or unlimited total quota can change. An unlimited quota cannot become finite. Update and status requests lock the voucher row shared with checkout, then compare `version`; redemption and restoration also increment it. The server returns `409 VOUCHER_VERSION_CONFLICT` for a stale version, `409 VOUCHER_CODE_EXISTS` for duplicate normalized code, `422 VOUCHER_CODE_IMMUTABLE` for a changed code, `422 VOUCHER_RULES_IMMUTABLE` for used rule changes, `422 VOUCHER_QUOTA_INVALID` for a reduced quota, `422 INVALID_VOUCHER_SCOPE` for unknown scope IDs, and `404 VOUCHER_NOT_FOUND` for an unknown ID. Invalid request shape uses 400; invalid business values use `422 INVALID_VOUCHER`.

List filters: `q` is case-insensitive literal substring of normalized code (including `%` and `_` as literal characters); `status` is optional. `from` and `to` are optional inclusive `Asia/Ho_Chi_Minh` calendar dates. A voucher overlaps the requested range when its unbounded or `[startsAt,endsAt)` validity window intersects `[from 00:00,to + 1 day 00:00)` in Vietnam time. `page` starts at 0; `size` defaults to 20 and cannot exceed 100. `sort` defaults to `createdAt,desc`; allowed fields are `code`, `startsAt`, `endsAt`, `usageCount`, and `createdAt`, each with `asc` or `desc`. Equal values use `id ASC` for stable ordering. Pagination returns `content`, `page`, `size`, `totalElements`, `totalPages` from one database read snapshot.
- CUSTOMER POST `/api/bookings/voucher-preview` nhận `{holdId,voucherCode}`, trả `{voucherCode,subtotal,discountAmount,serviceFee,totalAmount,serverNow}`. Không reserve quota; giữ lỗi ownership/expiry của hold. Mã sai/scope/window/minimum 422 `VOUCHER_NOT_APPLICABLE`; quota theo lỗi hiện có. Rate limit preview 20/phút/actor, export 5/phút/actor; Redis unavailable trả 503 thay vì bỏ kiểm tra.
- Audit list/detail ở `/api/admin/audit-logs[/{id}]` cho SUPER_ADMIN/CINEMA_MANAGER. List nhận `from,to` UTC bắt buộc, `[from,to)` tối đa 31 ngày, optional `cinemaId,action,actorId,entityType,entityId,requestId`, page=0/size=20/max=100; sort cố định `(createdAt DESC,id DESC)` và count/page cùng REPEATABLE_READ. Filter nghiệp vụ không hợp lệ trả `422 INVALID_AUDIT_FILTER`; UUID/Instant sai định dạng trả 400. Detail không thấy theo cùng scope trả `404 AUDIT_LOG_NOT_FOUND`; manager chưa được gán rạp trả 403. Response có `id,actorId,action,entityType,entityId,scopeType,cinemaId,requestId,createdAt,metadata`; không join user/entity hiện tại. Metadata legacy chỉ trả key allowlist và value đúng kiểu an toàn; bản ghi gốc không bị sửa. UNKNOWN/GLOBAL chỉ SUPER_ADMIN, CINEMA theo assignment; actor filter không cấp quyền. Không ghi audit đệ quy cho mỗi lần tra cứu.
- Reports: GET `/api/admin/reports/breakdown` với `from,to` (YYYY-MM-DD, ngày Việt Nam bao gồm hai đầu, tối đa 366 ngày), optional `cinemaId,movieId`, `groupBy=DAY|MOVIE|CINEMA|SHOWTIME` mặc định DAY. GET `/api/admin/reports/vouchers` dùng cùng date/cinema/movie filter và optional `voucherId`. Cả hai nhận page=0/size=20/max=100, sort allowlist `key,asc|key,desc` (date hoặc UUID dimension). UUID là tie-breaker ổn định. Filter nghiệp vụ không hợp lệ trả `422 INVALID_REPORT_FILTER`; UUID/date sai định dạng trả 400. SUPER_ADMIN xem toàn hệ thống; manager chỉ rạp được gán, scope rỗng/chéo rạp trả 403.
- Breakdown response: `groupBy,totals,asOf,content,page,size,totalElements,totalPages`. Totals gồm `grossRevenue,refundedAmount,netRevenue,bookings,seatsSold,soldSeats,capacity,occupancyPercent`; row thêm `key,label,movieId,cinemaId,showtimeId,startAt` (startAt là Instant UTC cho SHOWTIME). Tổng áp toàn filter; DAY zero-fill, nhóm khác có dòng refund-only/capacity-only. Occupancy là tổng sold/capacity của SCHEDULED showtimes theo startAt, loại BLOCKED; mẫu số 0 trả null ở API mới, summary cũ giữ 0.
- Voucher response cùng paging/totals/asOf, row có `voucherId,code`; metric `paidBookings,paidSeats,discountGranted,grossRevenue,refundedAmount,netRevenue,redemptions,restorations`. Payment SUCCESS theo paidAt, refund REFUNDED theo refundedAt, net có thể âm. Discount lấy snapshot booking, khôi phục quota không xóa lịch sử discount đã cấp; redemptions/restorations theo redeemedAt/restoredAt. Không trả global usageCount/quota cho manager. Không tính occupancy/ROI cho voucher.
- GET `/api/admin/reports/movies?cinemaId&q&page&size` trả PageResponse của `{id,title}` cho phim có lịch sử suất trong scope được cấp. Có cả phim archived; q là substring literal không phân biệt hoa/thường, tối đa 120 ký tự; page/size cùng giới hạn trên. Đây là read API cho bộ lọc của manager/SA, độc lập API quản trị phim chỉ dành SA. Giữ nguyên response summary. Mọi nguồn, totals và page dùng cùng REPEATABLE_READ read-only transaction, đọc qua port module sở hữu dữ liệu.
- GET `/api/admin/reports/export?report=BREAKDOWN|VOUCHERS` và `/api/admin/audit-logs/export` cho SUPER_ADMIN/CINEMA_MANAGER: cùng filter, quyền, metric và ordering với list; bỏ page/size, xuất toàn bộ kết quả tối đa 10.000 dòng. Reports yêu cầu from/to/report, optional cinemaId/movieId/groupBy/sort; VOUCHERS thêm voucherId, bỏ groupBy. Audit dùng from/to và các filter cinema/action/actor/entity/request như list. Quá giới hạn trả JSON `422 EXPORT_LIMIT_EXCEEDED` trước headers tải file, không cắt âm thầm.
- CSV trả `text/csv;charset=UTF-8`, UTF-8 BOM, CRLF, quote/escaping Unicode/comma/quote/newline; text formula/control prefix được thêm apostrophe, tiền số nguyên âm giữ numeric. Tên file cố định an toàn `reports-breakdown.csv`, `reports-vouchers.csv`, `audit-logs.csv`; `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`. Client Accept `text/csv, application/json` để nhận JSON lỗi. Audit CSV chỉ có id/createdAt/actorId/action/entityType/entityId/scopeType/cinemaId/requestId; không đọc/export JSON metadata, email/phone/QR/signature. Report CSV dùng dimension và metric của row list, không global quota.
- Query/count/encoding dùng một REPEATABLE_READ read-only snapshot. Audit count trước và keyset batch 500; report dùng cùng traversal/predicate với list, count trong lượt duyệt, encode từng row, dừng ở dòng 10.001. Source batch tối đa 500, không giữ toàn bộ row DTO; chỉ giữ artifact CSV có giới hạn. `LAK_EXPORT_TIMEOUT_SECONDS` 1–30 giây (mặc định 30), timeout trả JSON `503 EXPORT_TIMED_OUT`; API export cùng bucket 5/phút/actor, 429 + Retry-After; Redis unavailable 503 fail closed.
- Sau khi snapshot kết thúc, audit độc lập tối đa 5 giây ghi REPORT_EXPORTED/AUDIT_EXPORTED với actor, filter typed/sanitize, requestId, status GENERATED/FAILED; count/sizeBytes chỉ có khi tạo artifact thành công. GENERATED chứng minh server đã tạo artifact và ghi audit trước response, không chứng minh browser đã nhận. Explicit cinema filter ghi CINEMA; export nhiều/tất cả rạp ghi GLOBAL chỉ SA tra cứu, tránh lộ filter/aggregate xuyên scope. Hủy browser có thể không dừng server; không ghi sự kiện cho từng dòng/tra cứu.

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

Voucher updates audit only changed safe rule fields using explicit before/after metadata keys (discount, minimum/cap, quota, window and scope IDs), with GLOBAL scope in the mutation transaction. Detail/list reads use a consistent database snapshot for version/rules/scope.

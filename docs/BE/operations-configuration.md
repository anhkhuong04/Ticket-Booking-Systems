# Cấu hình vận hành backend

Backend chọn profile `local` khi không có profile nào được kích hoạt. Dùng
`SPRING_PROFILES_ACTIVE=test` cho test và `SPRING_PROFILES_ACTIVE=prod` cho
môi trường chạy thật. Profile không chứa secret; secret chỉ đi qua environment
hoặc file `.env` local bị Git bỏ qua.

## Biến môi trường

| Nhóm | Biến | Ghi chú |
| --- | --- | --- |
| PostgreSQL | `POSTGRES_URL`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Bắt buộc khi chạy backend. |
| Redis | `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Password không được ghi vào log. |
| HTTP | `BACKEND_PORT`, `CORS_ALLOWED_ORIGINS` | Chỉ khai báo origin frontend được phép. |
| Logging | `LOG_LEVEL` | Mặc định `INFO`; không đặt `DEBUG` ở production khi không điều tra sự cố. |
| Demo local | `DEMO_SEED_ENABLED`, `DEMO_MANAGER_PASSWORD` | 34 chi nhánh, manager/nhân viên, phim/giá/lịch chiếu/voucher và admin/khách demo. Password chỉ dùng khi tạo tài khoản lần đầu; xem [local seed](local-demo-seed.md). Không chạy nếu có `test` hoặc `prod`, kể cả cùng bật `local`. |
| Seat hold | `SEAT_HOLD_TTL`, `SEAT_HOLD_IDEMPOTENCY_TTL`, `SEAT_HOLD_EXPIRY_POLL_INTERVAL`, `SEAT_HOLD_EXPIRY_BATCH_SIZE` | PostgreSQL quyết định trạng thái; Redis chỉ mirror TTL sau commit. Poll interval phải nằm trong 15–30 giây. |
| Booking | `BOOKING_CHECKOUT_IDEMPOTENCY_TTL`, `PAYMENT_GRACE_PERIOD` | Checkout không gia hạn hold. Grace period mặc định 2 phút tạo `hard_deadline` sau `payment_deadline`. |
| Outbox | `OUTBOX_ENABLED`, `OUTBOX_BATCH_SIZE`, `OUTBOX_POLL_INTERVAL`, `OUTBOX_MAX_ATTEMPTS`, `OUTBOX_INITIAL_BACKOFF`, `OUTBOX_MAX_BACKOFF`, `OUTBOX_PROCESSING_TIMEOUT` | PostgreSQL vẫn là nguồn sự thật; Redis không quyết định trạng thái outbox. |
| Email | `MAIL_ENABLED`, `MAIL_PROVIDER`, `MAIL_ENDPOINT`, `MAIL_API_TOKEN`, `MAIL_FROM_ADDRESS` | Chỉ hỗ trợ provider `http` ở nền tảng hiện tại; `MAIL_API_TOKEN` là secret. |

Tham khảo `.env.example` để tạo `.env` local. Không commit `.env`, token, API
key, password, payload thanh toán hay nội dung email.

## Logging và metrics

Console log theo dạng key-value và luôn có các trường `request_id`,
`booking_code`, `payment_id`. Hai trường business để trống (`-`) khi luồng chưa
có booking hoặc payment. Chỉ đưa vào MDC các giá trị đã validate; không log
email người nhận, token, password, QR thô, nội dung email hoặc payload provider.

Actuator chỉ expose `health`, `info`, `metrics`; health detail không công khai.
Spring Boot cung cấp health indicator cho datasource và Redis. Endpoint
`/api/health` đồng thời ghi metric `lak.dependency.health.checks` theo
`dependency` (`postgresql`/`redis`) và `status` (`up`/`down`).
Overlay staging cung cấp dashboard, cảnh báo và endpoint Prometheus nội bộ. Xem [runbook LAK-103](incident-runbook.md) để cấu hình kênh trực và xử lý sự cố.

## Profile

- `local`: dùng `.env` local, log mức `LOG_LEVEL` (mặc định `INFO`).
- `test`: dùng Testcontainers PostgreSQL/Redis, tắt outbox scheduler và giảm log xuống `WARN`.
- `prod`: chỉ nhận cấu hình từ environment/secret store của runtime, log mức `INFO`, health detail vẫn bị ẩn và có xử lý forwarded headers.

## CSV export

`LAK_EXPORT_TIMEOUT_SECONDS=30` áp cho transaction nguồn REPEATABLE_READ; cấu hình hợp lệ 1–30 giây, ứng dụng từ chối giá trị ngoài khoảng. Audit artifact riêng tối đa 5 giây; Axios download timeout 35 giây. Reports/Audit chia sẻ `EXPORT_RATE_LIMIT=5`, `EXPORT_RATE_LIMIT_WINDOW=1m` theo actor trong Redis; Redis lỗi trả 503, không bypass. Proxy cần cho phép request tối thiểu 35 giây và headers Content-Disposition/Retry-After/X-Request-Id (CORS đã expose).

CSV tối đa 10.000 dòng, không lưu server hoặc cache; vượt limit 422, timeout 503 trước download. Thu hẹp filter khi gặp limit/timeout; không tăng quota/timeout để che query chậm. Các sự kiện REPORT_EXPORTED/AUDIT_EXPORTED status GENERATED nghĩa là artifact server đã tạo; hủy/đứt kết nối browser có thể xảy ra sau đó. FAILED không có count/sizeBytes vì chưa tạo artifact hoàn chỉnh. Không dùng những sự kiện này làm bằng chứng khách đã tải file.

## Production security gate (LAK-100)

`.env` chỉ import ở local. Production yêu cầu HTTPS cho CORS/payment checkout/reset URL, cookie secure, ba secret JWT/QR/webhook riêng biệt dài ít nhất 32 byte và không dùng placeholder. Chỉ chấp nhận INFO/WARN/ERROR/OFF cho root/package log; direct media signing bị tắt. Mỗi preview tối đa 20/phút/actor, export 5/phút/actor (cấu hình VOUCHER_PREVIEW_RATE_LIMIT[_WINDOW], EXPORT_RATE_LIMIT[_WINDOW]); Redis lỗi/không trả kết quả làm API rate limit trả 503 và Retry-After, không bỏ bảo vệ.

Flyway dùng FLYWAY_USER/FLYWAY_PASSWORD riêng; datasource POSTGRES_USER là runtime role. Runtime không superuser/createdb/createrole, không sở hữu hoặc có membership migration/schema/database owner, không CREATE schema public, không UPDATE/DELETE/TRUNCATE/TRIGGER audit_logs. Guard kiểm tra sau migration, trước phục vụ traffic. Ví dụ cấp quyền bằng tài khoản DBA trên database triển khai (không chạy bằng runtime):

```sql
GRANT CONNECT ON DATABASE lak TO lak_runtime;
GRANT USAGE ON SCHEMA public TO lak_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO lak_runtime;
REVOKE UPDATE, DELETE, TRUNCATE, TRIGGER ON audit_logs FROM lak_runtime;
```

Tạo role/password và chạy migration bằng owner trước; cấp lại quyền sau mỗi migration nếu không có provisioning riêng. Không grant runtime vào migrator. Không vô hiệu trigger để sửa/xóa audit. Reverse proxy phải bỏ Forwarded/X-Forwarded-* do client gửi, tự đặt trusted headers; TLS tại proxy, origin HTTPS explicit. Xem [Docker staging và phục hồi PostgreSQL](staging-deployment.md) để triển khai với migration job riêng, cấp quyền runtime và diễn tập backup/restore/rollback.

Media chuyển qua backend để kiểm tra byte count thực. Cloudinary preset không chứng minh size limit; tham khảo [upload presets](https://cloudinary.com/documentation/upload_presets). Adapter gửi allowed_formats và từ chối format/URL response sai; timeout/lỗi không log provider body. Test dùng provider giả tại boundary, chưa thực hiện upload vào tài khoản Cloudinary thật.

Dependency audit ngày 2026-10-13: source-map-js được vá từ 1.2.1 lên 1.2.2; Tomcat 11.0.24 lên 11.0.25 và Jackson BOM 3.1.5 lên 3.1.7 theo advisory OSV. npm audit và runtime Maven querybatch cần chạy lại khi dependency đổi; không xem snapshot này là bảo đảm vĩnh viễn. Tra cứu [OSV batch API](https://google.github.io/osv.dev/post-v1-querybatch/) và [PostgreSQL privilege functions](https://www.postgresql.org/docs/17/functions-info.html) cho cách kiểm tra dependency/quyền.

# LAK Movie Ticket Booking — Tiến độ và kế hoạch triển khai

> Cập nhật: 2026-10-13. Đối chiếu `backend/src`, `frontend/src`, migration, test, CI và các tài liệu nghiệp vụ/kiến trúc/UI liên quan trong `docs`.
> Phạm vi LAK-200 do người dùng chọn: quản trị voucher, điều kiện theo phim/rạp, tra cứu audit, breakdown báo cáo và xuất CSV.
> Đã hoàn tất các task P0 nền và LAK-200.2/200.3/200.5/200.7/200.8 trên nhánh `feat/p0-voucher-audit-security`; đang chốt 200.9 theo yêu cầu 2026-10-13. LAK-104/200.11 chờ đủ P1. `[x]` không thay cho nghiệm thu release.

## Quy ước và ràng buộc

- `[ ]` chưa làm; `[-]` đang làm; `[x]` hoàn tất; `[!]` bị chặn. P0: an toàn giao dịch; P1: hoàn tất MVP; P2: mở rộng vận hành; P3: mở rộng sản phẩm.
- Nguồn sự thật: `docs/BE/design-systems.md`; UI/UX: `docs/FE/ui-ux.md`; layout: `docs/FE/wireframes.md`; boundary: `docs/BE/backend-architecture.md`. Đề xuất trong plan chưa phải business rule đã chốt.
- Giữ modular monolith; giao tiếp qua application interface/domain event, không gọi repository xuyên module. PostgreSQL quyết định transaction, locking và idempotency; Redis/WebSocket chỉ hỗ trợ.
- Giữ hold 5 phút, grace period 2 phút, đóng bán trước giờ chiếu 5 phút, refund khách trước giờ chiếu ít nhất 45 phút. Checkout/preview không gia hạn hold; redirect không xác nhận payment; tiền trễ không phát vé.
- Backend tính và snapshot giá/giảm giá; UUID, VND số nguyên, `Instant`/`Clock`, UTC khi lưu và `Asia/Ho_Chi_Minh` khi hiển thị. Không log/trả token, QR thô, secret, PII hoặc lỗi nội bộ.
- Schema thay đổi bằng migration tiến tới; không sửa V1–V23 đã có. Giữ compatibility API hiện tại, update docs và test cùng thay đổi.
- Mỗi task quan trọng có kiểm tra phù hợp và Conventional Commit riêng; chỉ stage file thuộc task, không push nếu chưa được yêu cầu.

## Tiến độ đã triển khai — rút gọn

| Trạng thái | Task đã hoàn thành | Kết quả hiện có |
| --- | --- | --- |
| [x] | LAK-000 | Frontend/backend, health API, PostgreSQL/Redis Compose, Flyway, CI. |
| [x] | LAK-010, 011, 012, 013, 014, 015 | Module skeleton/ArchUnit, lỗi API/pagination/request ID, Testcontainers, outbox, observability, email adapter. |
| [x] | LAK-020, 021, 022, 023, 024 | Identity schema, login/session/refresh/logout, RBAC, auth frontend, password reset. |
| [x] | LAK-030, 031, 032, 033, 034, 035 | Catalog, cinema/phòng/ghế, khám phá phim, cinema scope, quản trị và media. |
| [x] | LAK-040, 041, 042, 043, 044 | Price profile/rule, chống trùng lịch, snapshot suất/giá/ghế, API lịch chiếu, UI chọn suất và quản trị. |
| [x] | LAK-050, 051, 052, 053 | Atomic seat hold, expiry/Redis/realtime, concurrency test, sơ đồ ghế/countdown. |
| [x] | LAK-061, 062, 063, 064 | Checkout idempotent, tổng tiền snapshot, voucher cơ bản, nền phát hành một ticket/booking. |
| [x] | LAK-070, 071, 072, 073, 074 | Payment sandbox, webhook xác minh/idempotent, deadline/reconciliation, payment result và refund tiền trễ. |
| [x] | LAK-080, 081, 082, 083 | API vé, vé/lịch sử khách, email/resend, scanner có role/cinema scope. |
| [x] | LAK-089, 090, 091, 092, 093 | Hủy suất/refund toàn booking, UI refund, vận hành admin; dashboard summary/daily/top movies/alerts. Reports chi tiết chưa có. |
| [x] | LAK-101 | `RevenueJourneyE2EIT` kiểm thử hành trình qua API; frontend có test component. Chưa có bằng chứng browser E2E đầy đủ. |

Source còn có customer profile/billing, movie credits, i18n Việt/Anh và home banner có version/soft archive (migration đến V23); đây là phần bổ sung ngoài danh sách task cũ.

## Các task MVP còn mở

- [x] **LAK-100 · P0 — Security hardening:** đã sửa các findings review; verify BE 49 unit + 120 IT/concurrency, FE lint/typecheck/42 test/build đạt. Production guard, upload qua backend, rate limit fail closed và dependency patches; actual deploy/provider-account checks thuộc nghiệm thu release.
- [ ] **LAK-102 · P1 — Docker hóa và triển khai:** hiện Compose mới chạy PostgreSQL/Redis; cần image frontend/backend non-root, readiness, migration/rollback và backup/restore. Phụ thuộc LAK-101.
- [ ] **LAK-103 · P1 — Monitoring/runbook:** có health/metrics nền; còn dashboard/cảnh báo hold/payment/refund/outbox và hướng dẫn xử lý sự cố. Phụ thuộc LAK-014, 102.
- [ ] **LAK-104 · P0 — Release candidate:** CI, migration rỗng/nâng cấp, browser E2E, responsive/accessibility/security smoke và rollback. Phụ thuộc LAK-100, 102, 103.

**Ưu tiên lập kế hoạch hiện tại:** LAK-200. Các task release ở trên vẫn còn mở; LAK-200 không chứng minh MVP đã sẵn sàng production.

## LAK-200 · P2 — Voucher và audit/reporting chuyên sâu: implementation plan

- [ ] **LAK-200 — Hoàn thành các task 200.0–200.11 và đạt nghiệm thu bên dưới.**

> Thực hiện bằng `superpowers:executing-plans` và TDD. User đã chọn P0 + phụ thuộc backend tối thiểu, nhánh riêng tại thư mục hiện tại; các đề xuất quota/quyền/tổng tiền 0 được đưa vào canonical spec trước code.

**Goal:** Admin vận hành voucher an toàn, truy vết thay đổi và phân tích/xuất số liệu đúng payment/refund, đúng phạm vi rạp.

**Architecture:** Mở rộng module `voucher`, `audit`, `reporting` hiện có. Quota và audit thay đổi dữ liệu đi cùng transaction nghiệp vụ; báo cáo dùng query chỉ đọc qua application contract do module sở hữu dữ liệu cung cấp. Frontend dùng shell/API client/design token hiện hữu.

**Tech stack:** Java 21/Spring Boot 4, JDBC/PostgreSQL/Flyway; React/TypeScript/Vite/Router/Axios/Tailwind, JUnit/Testcontainers/ArchUnit và Vitest/Testing Library. Chưa cần dependency, BI engine hoặc dịch vụ mới.

**Spec:** baseline trong `docs/BE/design-systems.md` §§6–11, 13; `docs/FE/ui-ux.md` C09/A01/A10/A12 và wireframe tương ứng. LAK-200.0 bổ sung/chốt spec còn thiếu trước code; task phía sau phụ thuộc spec đó.

### Baseline trước đợt P0 — hiện trạng và khoảng trống

| Phần | Source hiện có | Khoảng trống cần giải quyết |
| --- | --- | --- |
| Voucher | `voucher/infrastructure/JdbcVoucherRedemption.java`, V11/V15; FIXED/PERCENT, min order/cap, thời hạn `[startsAt, endsAt)`, quota tổng/user, row lock và `restored_at`. `BookingCheckoutIT` có test quota concurrent. | Chưa có admin controller/query/write API, UI quản trị, điều kiện phim/rạp hoặc preview. Quota tăng lúc checkout; expiry payment chưa gọi khôi phục quota. |
| Customer voucher | `reservation/SeatSelectionPage.tsx` nhập mã trước checkout, lưu key/payload để retry; `booking/CheckoutPage.tsx` chỉ đọc snapshot booking. | Docs đặt input voucher tại checkout C09, source đặt ở bước ghế. Cần thống nhất UX; không sửa voucher trên booking đã tạo hoặc replay bằng payload mới. |
| Audit | V4 `audit_logs`, `AuditLogWriter`, `JdbcDeniedAccessAudit`, `JdbcShowtimeCancellationAudit`; catalog/cinema/pricing/refund/user/banner có ghi log. | Chưa có list/detail API/UI, request ID/scope có cấu trúc, metadata trước/sau nhất quán. Append-only mới là quy ước; chưa có trigger chặn UPDATE/DELETE. |
| Reporting | `ReportingController`, `JdbcReportingQuery`, V21; summary/daily/previous period/top 5/alerts; `ReportingSummaryIT`, `AdminDashboardPage.test.tsx`. | Chưa có movie filter, breakdown/phân trang, voucher statistics hoặc CSV. Reports/Voucher disabled trong `AdminShell.tsx`; chưa có routes ở `App.tsx`. |
| Boundary | `ArchitectureTests` kiểm tra package/cycle; reporting hiện join trực tiếp nhiều bảng qua JDBC. | Test Java không bắt ownership của SQL. Query mới phải qua contract sở hữu dữ liệu; đưa các phần reporting SQL liên quan sau boundary cùng regression summary, không mở rộng sang refactor toàn bộ operations. |

### Phạm vi và lựa chọn thiết kế

- Triển khai theo ba phần: voucher → audit tra cứu → reporting/CSV; audit writer/scoping là nền dùng chung và làm sớm. Mỗi phần có thể nghiệm thu riêng.
- Phương án chọn: query trực tiếp PostgreSQL trong transaction chỉ đọc, qua port của module dữ liệu; phù hợp quy mô và tránh độ trễ projection. Materialized view/projection chỉ xem xét sau đo query; kho BI riêng có chi phí vận hành chưa cần ở đợt này.
- Read port/DTO nguồn thuộc application của module sở hữu, không import DTO từ reporting trở lại payment/refund/booking (tránh cycle). LAK-200.0 phải chốt cách kết hợp aggregate facts theo dimension; không chuyển nguyên JOIN xuyên module sang adapter khác rồi coi đó là đã bảo vệ ownership. Nếu không thể đáp ứng truy vấn qua port với hiệu năng cần thiết, review projection thuộc reporting trước khi code.
- Voucher một mã/booking, FIXED/PERCENT, một tập phim và một tập rạp tùy chọn. Tập rỗng không giới hạn; giữa hai tập là AND, trong mỗi tập là OR. Giảm trên toàn subtotal booking, không phân bổ từng ghế.
- Quản trị voucher đề xuất chỉ `SUPER_ADMIN`; manager xem báo cáo/redemption thuộc rạp được gán. Audit manager chỉ thấy sự kiện có scope rạp rõ và metadata an toàn; global/unknown chỉ `SUPER_ADMIN`.
- Reports breakdown theo DAY/MOVIE/CINEMA/SHOWTIME; bảng voucher riêng, không áp occupancy cho voucher. CSV đồng bộ có giới hạn; không làm scheduled export, PDF/XLSX hoặc gửi email.
- Ngoài đợt này: campaign/budget/segment, stacking voucher, loyalty, discount từng ghế, tự sửa dữ liệu reconciliation, hệ BI và mở rộng LAK-201.

### Quyết định nghiệp vụ cần chốt tại LAK-200.0

1. **Quota lifecycle:** baseline tiêu thụ ngay checkout; refund khách khôi phục lúc chấp nhận yêu cầu, hủy suất đã trả tiền dùng `cancelledAt`; voucher hết hạn không khôi phục. Đề xuất bổ sung khôi phục một lần khi booking chưa trả tiền hết hạn/hủy suất, chỉ nếu mã còn hạn tại thời điểm kết thúc booking. Phải duyệt rule này trước LAK-200.6; không tự đổi sang tiêu thụ tại payment success.
2. **Tổng tiền 0:** discount hiện có thể bằng subtotal, trong khi webhook sandbox từ chối `amount <= 0` và refund cũng yêu cầu số tiền dương. Đề xuất từ chối voucher làm total bằng 0 bằng `422 VOUCHER_ZERO_TOTAL_UNSUPPORTED`; không phát vé miễn phí hoặc tự giảm bớt discount. Cần chốt/cập nhật contract trước code.
3. **Quyền và sửa voucher:** duyệt ma trận quyền đề xuất; code và discount/scope/window bất biến sau redemption đầu tiên. Cho sửa trước khi dùng; sau khi dùng chỉ đổi ACTIVE/INACTIVE và tăng quota; muốn điều kiện mới tạo mã mới. Dùng `version`, không xóa vật lý mã đã phát hành.
4. **Audit lịch sử:** giữ nguyên log cũ, không suy diễn scope từ entity hiện tại hoặc sửa log cũ để backfill. Null/không chứng minh được scope chỉ SA đọc. Chưa tự xóa theo retention; chốt lưu trữ/archival trước một task riêng nếu cần.
5. **Giới hạn đề xuất:** ngày báo cáo tối đa 366 (như API hiện tại), audit list/CSV tối đa 31 ngày, CSV tối đa 10.000 dòng; vượt giới hạn trả `422 EXPORT_LIMIT_EXCEEDED`, không cắt dữ liệu âm thầm. Giới hạn là đề xuất vận hành, chưa phải cam kết hiệu năng.

### Contract và định nghĩa dùng chung

- Admin voucher: `GET/POST /api/admin/vouchers`, `GET/PUT /api/admin/vouchers/{id}`, `PUT /api/admin/vouchers/{id}/status`; body ghi có `version`, không nhận `usageCount`. List dùng `PageResponse`, page=0/size=20/max=100, sort allowlist, thứ tự phụ theo ID.
- Preview: `POST /api/bookings/voucher-preview {holdId, voucherCode}` cho CUSTOMER; server đọc hold/giá, trả `voucherCode, subtotal, discountAmount, serviceFee, totalAmount, serverNow`. Không tạo booking/redemption hoặc giữ quota; checkout tái kiểm tra toàn bộ và có thể từ chối dù preview vừa thành công.
- Audit: `GET /api/admin/audit-logs` và `GET /api/admin/audit-logs/{id}`; filter thời gian UTC `[from,to)`, cinema/action/actor/entity/requestId; list phân trang, sort `(createdAt DESC,id DESC)`; detail áp cùng quyền với list. Không nhận metadata SQL hoặc raw query từ client.
- Reports: giữ nguyên `GET /api/admin/reports/summary`. Thêm `GET /api/admin/reports/breakdown` (from/to/cinemaId/movieId/groupBy/page/size/sort) và `/api/admin/reports/vouchers` (thêm voucherId); metric/totals/asOf và trang dữ liệu cùng snapshot `REPEATABLE_READ`.
- Doanh thu: `grossRevenue` = payment SUCCESS theo `paid_at`; `refundedAmount` = refund REFUNDED theo `refunded_at`; `netRevenue = grossRevenue - refundedAmount`. Giữ tiền trễ SUCCESS như baseline; refund khác kỳ có thể khiến net âm.
- `bookings`/`seatsSold` là giao dịch/booking_items bán gộp theo paid_at, không trừ lại sau refund, không đếm ticket entity. Occupancy dùng SOLD/ghế không BLOCKED của suất SCHEDULED bắt đầu trong kỳ; tổng là tỷ lệ của tổng tử/mẫu, không trung bình phần trăm từng dòng.
- Báo cáo voucher: `paidBookings`, `paidSeats`, `discountGranted` theo payment SUCCESS.paid_at và discount snapshot; revenue/refund theo sự kiện riêng như trên. `redemptions`/`restorations` theo redeemed_at/restored_at là lịch sử quota, phải ghi rõ mốc riêng; không trộn usage_count hiện tại thành số thanh toán trong kỳ hoặc gọi chỉ số này là ROI.
- CSV: `/api/admin/reports/export` với report=BREAKDOWN|VOUCHERS và `/api/admin/audit-logs/export`; cùng filter/quyền/metric với màn tương ứng, xuất toàn bộ kết quả trong giới hạn, không chỉ trang UI. UTF-8/BOM, quoting CR/LF/quote đúng, vô hiệu công thức ở ô text bắt đầu bằng `= + - @`/control prefix; tiền số nguyên, giữ số âm hợp lệ. Không xuất PII, raw metadata, token/QR.

### LAK-200.0 — Chốt spec và contract (P0, hoàn tất)

- [x] Cập nhật canonical docs backend/UI/wireframe cho scope, quota, preview, audit và reporting. Sửa tham chiếu: C06 là Checkout, C09 là Booking Detail; input voucher ở C05 như source.
- [x] Chốt 5 quyết định theo plan: terminal quota restoration, chặn total=0, SA quản trị/immutable rules sau redemption, audit UNKNOWN lịch sử, giới hạn list/export. Preview 20/phút; export 5/phút.
- [x] Đối chiếu fixtures/source, review spec và `git diff --check`; commit `docs: define voucher audit and reporting contracts`.
- **Đầu ra:** spec rõ, không còn lựa chọn business rule chưa duyệt; kế hoạch task phía sau đồng bộ với spec.

### LAK-200.1 — Audit có scope, tracing và append-only (P0)

- **Phụ thuộc:** 200.0. **Files:** thêm `audit/application/AuditRecord.java`, `audit/infrastructure/JdbcAuditLogWriter.java`; sửa `AuditLogWriter.java`, hai adapter audit hiện tại; migration mới `V24__extend_audit_context.sql` (kiểm tra số migration mới nhất khi bắt đầu).
- **Interface:** bổ sung `AuditLogWriter.record(AuditRecord record)`; giữ overload cũ để chuyển tiếp. Record gồm actor/action/entity, scopeType GLOBAL|CINEMA|UNKNOWN, cinemaId, requestId, metadata đã allowlist; actor null cho job hệ thống.
- [x] Viết test `audit/infrastructure/AuditLogWriterIT.java`: context, JSON có quote/newline, rollback business mutation, denied/requested audit sống theo semantics hiện có, DB chặn UPDATE/DELETE.
- [x] Thêm scope/request_id, CHECK scope/cinema, index `(cinema_id,created_at DESC,id DESC)` và entity/time; log cũ UNKNOWN, trigger bất biến. Migration cần chạy bằng chủ schema, runtime không có quyền tắt trigger.
- [x] Dùng serializer JSON của stack thay nối chuỗi. Audit mutation cùng transaction; audit request/denial độc lập chỉ ở flow đã quy định, không biến mọi audit thành REQUIRES_NEW. Không ghi snapshot DTO/payload hoặc PII tự do.
- [x] Chạy test audit + migration + ArchitectureTests; commit `feat: add scoped immutable audit records`.

### LAK-200.2 — Quản trị voucher backend (P1, hoàn tất)

- **Phụ thuộc:** 200.0, 200.1. **Files:** thêm `voucher/application/VoucherAdministration.java`, `VoucherWriteCommand.java`, `VoucherAdminView.java`, `VoucherSearchCriteria.java`; `voucher/api/VoucherAdministrationController.java`, `voucher/infrastructure/JdbcVoucherAdministration.java`; schema V25 `extend_voucher_scope.sql` đã có version và bảng `voucher_movies`/`voucher_cinemas` có FK/composite PK; không tạo migration trùng.
- **Interface:** `search(criteria): VoucherSearchResult (controller trả PageResponse<VoucherAdminView>)`, `find(id)`, `create(actorId,command)`, `update(actorId,id,command)`, `setStatus(actorId,id,version,status)`; DTO gồm điều kiện/quota/version, count do server trả.
- [x] Viết `voucher/infrastructure/VoucherAdministrationIT.java`: code trim/uppercase/unique; percent 1–100; window/cap/quota; SA-only; stale version=409; sửa đồng thời checkout; không sửa snapshot/lượt dùng.
- [x] Implement API ở trên, ACTIVE/INACTIVE như schema hiện hữu; không thêm DRAFT/EXPIRED state DB. Update khóa cùng row với redemption rồi kiểm tra version/chính sách đã dùng; không giảm quota thấp hơn usage_count; audit before/after allowlist, GLOBAL.
- [x] Test migration nâng cấp voucher/redemption cũ và schema rỗng; test CRUD/security/ArchUnit; commit `feat: add voucher administration APIs`.

### LAK-200.3 — Màn quản trị voucher A10 (P1, hoàn tất)

- **Phụ thuộc:** 200.2. **Files:** `AdminVouchersPage.tsx`, `VoucherEditorForm.tsx`, `voucherAdminApi.ts`, `voucherUi.ts`, `voucherTranslations.ts` và test trong `frontend/src/features/admin/`; route/menu trong `App.tsx`/`AdminShell.tsx`, dialog dùng lại `AdminDialog.tsx`.
- [x] Test create/edit/status/filter/pagination, manager bị chặn, conflict version buộc reload; form khóa field đã dùng, chỉ đọc usage_count.
- [x] Route SA-only `/admin/vouchers`; filter URL; form FIXED/PERCENT/window/quota/phim/rạp và giờ Việt Nam ↔ UTC; nhãn hết hạn/chưa bắt đầu suy ra từ thời gian, tách khỏi ACTIVE/INACTIVE.
- [x] Loading/empty/error/retry, xác nhận đổi status, keyboard/focus, bộ lọc mobile và copy Việt/Anh; menu đã bật. FE lint/typecheck/58 test/build đạt với tối đa 2 Vitest workers. Browser QA thực tế thuộc LAK-200.11.

### LAK-200.4 — Điều kiện phim/rạp và preview backend (P0)

- **Phụ thuộc tối thiểu đã đạt:** V25 version/scope tables của 200.2; CRUD admin vẫn P1. **Files:** thêm `voucher/application/VoucherEligibilityContext.java`, `VoucherEvaluation.java`, `VoucherPreview.java`, `voucher/domain/VoucherDiscountPolicy.java`; sửa `VoucherRedemptionCommand.java`, `JdbcVoucherRedemption.java`, `booking/api/BookingController.java`, `booking/infrastructure/JdbcBookingCheckout.java`; thêm `booking/application/BookingVoucherPreview.java` và `booking/infrastructure/JdbcBookingVoucherPreview.java`.
- **Interface:** `VoucherPreview.preview(userId,code,context): VoucherEvaluation`; context gồm showtimeId/movieId/cinemaId/subtotal từ server. `BookingVoucherPreview.preview(userId,holdId,code)` trả money DTO đã định nghĩa; redeem nhận cùng context, vẫn atomic trong checkout.
- [x] Viết `voucher/domain/VoucherDiscountPolicyTests.java`, `booking/infrastructure/BookingVoucherPreviewIT.java`; mở rộng `reservation/infrastructure/BookingCheckoutIT.java`: scope AND/OR, tập rỗng, thời hạn boundary, min/cap/overflow, tổng 0 theo rule đã duyệt.
- [x] Preview đọc hold đúng chủ và giá qua application port; thêm read port showtime/seat nếu hiện tại chỉ có method khóa/ghi. Không để voucher gọi booking/reservation ngược chiều hoặc tin movie/cinema/subtotal client.
- [x] Dùng chung evaluator trong preview và redeem; redeem vẫn khóa row/recheck quota/time/scope. Preview không thay quota/deadline; tranh quota sau preview phải trả lỗi nghiệp vụ rõ.
- [x] Thêm rule CUSTOMER và rate limit riêng cho preview trong `authorization/infrastructure/SecurityConfiguration.java`, `RedisApiRateLimitFilter.java`, `common/config/RateLimitProperties.java`; cập nhật config/docs, chạy BE checks; commit `feat: validate voucher scope and preview discounts`.

### LAK-200.5 — Preview voucher và retry an toàn phía khách (P1, hoàn tất)

- **Phụ thuộc:** 200.4. **Files:** thêm `frontend/src/features/booking/voucherApi.ts`, `VoucherEntry.tsx` và test; sửa `reservation/SeatSelectionPage.tsx`, test hiện hữu, `booking/CheckoutPage.tsx` khi cần trình bày snapshot, `shared/i18n/apiError.ts` và `i18n.ts`.
- [x] Viết test mã đúng/sai, preview stale khi đổi mã/ghế, quota mất sau preview, hold hết hạn, network timeout và retry cùng key/payload.
- [x] Giữ input trước khi tạo booking như source; đồng bộ C09/wireframe ở 200.0. Áp dụng/xóa mã chỉ thay preview; show totals từ server, note preview chưa giữ lượt. Booking tạo rồi chỉ đọc snapshot, không có API đổi voucher ngầm.
- [x] Chặn đổi payload khi checkout chưa chắc chắn; chỉ cấp key mới sau lỗi xác định theo contract. Preview không reset countdown hoặc tạo booking; hỗ trợ mobile/keyboard/aria-live lỗi, chạy FE checks; commit `feat: preview vouchers before checkout`.
- **Kiểm tra:** frontend lint/typecheck/64 test/build đạt; có regression cho quota mất sau preview, hold expiry và replay checkout sau GET hold 410.

### LAK-200.6 — Khép kín quota theo lifecycle đã duyệt (P0)

- **Phụ thuộc:** 200.0, 200.4; policy phải được chốt trước task. **Files:** sửa `VoucherRedemption.java`, `JdbcVoucherRedemption.java`, `booking/application/BookingPaymentAccess.java`, `booking/infrastructure/JdbcBookingCheckout.java`, `payment/infrastructure/JdbcPaymentManagement.java`, `refund/infrastructure/JdbcRefundManagement.java`; migration mới thêm reason cho restoration nếu policy mở rộng được duyệt.
- **Interface:** mở rộng `restoreForRefund(bookingId,at)` bằng `releaseForTerminalBooking(bookingId,terminalAt,reason)` nếu duyệt expiry restoration; booking orchestration gọi voucher, payment không ghi bảng voucher trực tiếp. Giữ restored_at và lịch sử redemption để tương thích.
- [x] Viết `voucher/infrastructure/VoucherLifecycleConcurrencyIT.java`: expiry/refund/hủy suất đồng thời chỉ giảm quota một lần; replay không âm, tổng/user count đồng nhất, hết hạn mã không restore, payment trễ không phát vé/restore lần hai, audit/transaction rollback.
- [x] Thống nhất lock order voucher → redemption trong mọi đường khôi phục (checkout vốn khóa voucher), ngoài payment/booking/ticket/seat locks; test race với checkout/expiry và giới hạn timeout để phát hiện deadlock. Race update/redeem thuộc 200.2 (P1).
- [x] Nếu chọn giữ baseline, giữ hành vi quota và bổ sung docs/test cho booking unpaid/late-payment; nếu duyệt mở rộng, thêm terminal release theo application contract trong transaction và snapshot thời điểm đã chốt. Không thêm state machine/free-ticket flow.
- [x] Chạy concurrency + BookingCheckoutIT/PaymentWorkflowIT/RefundWorkflowIT; commit `fix: enforce voucher quota lifecycle`.

### LAK-200.7 — Tra cứu audit backend và màn admin (P1, hoàn tất)

- **Phụ thuộc:** 200.1, 200.2, 200.6. **Files:** thêm `audit/application/AuditQuery.java`, `AuditSearchCriteria.java`, `AuditLogView.java`, `audit/infrastructure/JdbcAuditQuery.java`, `audit/api/AuditController.java`; thêm `frontend/src/features/admin/AdminAuditPage.tsx`, `auditApi.ts`; sửa route/menu/i18n.
- **Interface:** `AuditQuery.search(criteria,authorizedScope): PageResponse<AuditLogView>`, `find(id,authorizedScope)`; scope từ backend, không dùng actorId filter để cấp quyền. Route `/admin/audit` cho SA/manager có scope.
- [x] Viết `audit/infrastructure/AuditQueryIT.java` + `AdminAuditPage.test.tsx`: list/detail cùng quyền, manager scope rỗng/chéo rạp, log cũ/global bị ẩn, stable pagination, filter requestId/entity, metadata không chứa PII/secret.
- [x] Chuyển các writer catalog/cinema/showtime/refund/operations/banner sang AuditRecord có scope snapshot; global user/catalog/banner/giá toàn hệ thống chỉ SA thấy. Trước/sau chỉ field thay đổi an toàn; audit không join entity mutable để xác định quyền lịch sử. Thêm action redeem/restore/update voucher; không log mọi preview lỗi gây spam.
- [x] Tạo bảng filter URL, detail drawer chỉ đọc, link entity theo quyền, loading/empty/retry, keyboard/focus/mobile. Audit đọc/xuất có record riêng nếu spec yêu cầu, tránh tự ghi đệ quy mỗi request writer.
- [x] Chạy test scope/rollback/audit và FE checks; commit `feat: add scoped audit log search`.
- **Kiểm tra:** BE verify 49 unit + 125 integration + 22 concurrency, 0 lỗi/skip; FE lint/typecheck/66 test/build đạt. Đã thêm test timeout cho audit request độc lập và thu hẹp lock hủy suất để tránh FK deadlock. Browser QA thực tế vẫn thuộc 200.11.

### LAK-200.8 — Báo cáo breakdown và voucher backend (P1, hoàn tất)

- **Phụ thuộc:** 200.0, 200.4, 200.6. **Files:** `ReportingController.java`, `ReportingQuery.java`; `ReportQueryService.java`, `ReportingMetricsCollector.java`, criteria/DTO trong application thay `JdbcReportingQuery.java`; read ports/adapters payment/refund/booking/showtime/voucher/cinema/catalog/ticketing, V27 index booking cursor.
- **Interfaces:** `breakdown(criteria,authorizedScope): ReportBreakdown`, `vouchers(criteria,authorizedScope): VoucherReport`; response có totals/asOf/content/page metadata. Read port dự kiến: `payment/application/PaymentReportingQuery.java`, `refund/application/RefundReportingQuery.java`, `booking/application/BookingReportingQuery.java`, `showtime/application/ShowtimeReportingQuery.java`, `voucher/application/VoucherReportingQuery.java`, adapter JDBC tương ứng trong infrastructure từng module. Chốt signature/DTO nguồn tại 200.0, trả aggregate facts theo dimension/filter, không trả toàn bộ entity hoặc tải cả bảng lên Java.
- [x] Viết `reporting/infrastructure/ReportingBreakdownIT.java`, `VoucherReportingIT.java`; mở rộng `ReportingSummaryIT.java`: một booking nhiều ghế/multiple payment attempt, refund khác kỳ/net âm, mốc 00:00 Việt Nam, canceled/blocked/mẫu số 0, manager scope rỗng, voucher restored không xóa lịch sử discount paid.
- [x] Dùng chung metric/filter logic với summary; di chuyển phần SQL nguồn có liên quan sau application port, giữ contract summary cũ. Tổng/revenue/refund/ghế/occupancy và trang dữ liệu cùng REPEATABLE_READ; breakdown có dòng refund-only và suất không giao dịch nhưng có capacity, không mất chúng do inner join chỉ payment.
- [x] Pagination/sort allowlist và ID tie-breaker; group DAY zero-fill; total tính toàn filter, không cộng một trang. Scope/movie filter áp đồng nhất cả payment/refund/showtime; không cộng occupancy của nhiều dòng.
- [x] EXPLAIN ANALYZE với fixture nhiều rạp/suất/payment/refund, ghi kết quả trước/sau index; chạy BE regression/ArchUnit; commit `feat: add detailed revenue and voucher reports`.
- **Kiểm tra:** `cmd /c mvnw.cmd clean verify` — 49 unit + 147 integration + 22 concurrency, 0 lỗi/skip. Snapshot concurrent refund, summary regression và fixture 20 rạp/20.000 payment-refund đạt; query plan tại `docs/BE/reporting-query-performance.md`. Default sort theo date/UUID key, batch 500 và page storage tối đa 100.

### LAK-200.9 — Màn Reports A12 và drill-down (P1)

- **Phụ thuộc:** 200.8. **Files:** thêm `frontend/src/features/admin/AdminReportsPage.tsx`, `ReportBreakdownTable.tsx`, `reportingApi.ts` và test; sửa `App.tsx`, `AdminShell.tsx`, `AdminDashboardPage.tsx`, `i18n.ts`.
- [ ] Viết test date/cinema/movie/group filter URL, scope manager, pagination tổng không đổi, net âm, occupancy mẫu số 0, stale response, voucher metric đúng nhãn và retry.
- [ ] Bật `/admin/reports`, dùng A12 layout: filter, KPI, chart nếu có ích, breakdown table và tab voucher. Drill-down dashboard giữ filter; server cấp totals, FE không tính từ trang bảng hoặc Top 5. Time/payment metrics và occupancy theo start_at phải có nhãn rõ.
- [ ] Chọn rạp đúng scope, format timezone/VND/Việt-Anh, loading/empty/error/retry, mobile/focus/semantic table. Với báo cáo nhiều trang chưa thể so tổng dòng với total, không báo lệch giả; kiểm tra reconciliation với dữ liệu đầy đủ hoặc server-provided totals.
- [ ] Chạy FE checks/regression dashboard; commit `feat: add detailed admin reports screen`.

### LAK-200.10 — CSV báo cáo/audit có giới hạn và truy vết (P1)

- **Phụ thuộc:** 200.7, 200.8, 200.9. **Files:** thêm `reporting/application/ReportExport.java`, `reporting/api/ReportExportController.java`, `audit/application/AuditExport.java`; mở rộng AuditController/query; helper CSV trong `common` chỉ encoding; thêm nút export trong AdminReportsPage/AdminAuditPage và API tương ứng; sửa rate-limit/config/docs.
- [ ] Viết `reporting/api/ReportExportIT.java`, `audit/api/AuditExportIT.java` và FE test: cross-scope, full filter không chỉ trang, Unicode/dấu phẩy/quote/newline, formula text, tiền âm là số, quá 10.000 dòng từ chối, cancel/retry/error không tải file lỗi JSON.
- [ ] Query/count/export dùng một snapshot REPEATABLE_READ, bounded memory và cùng predicate với list; vượt limit fail trước headers/download. Audit export chỉ field allowlist, không xuất JSON metadata tự do, email/phone/QR/signature.
- [ ] Audit hành động xuất với actor/filter đã sanitize/count/requestId/status; chỉ ghi hoàn tất khi server tạo artifact thành công, không khẳng định browser đã nhận. Thêm rate limit và timeout, Content-Disposition tên file an toàn, UTF-8 BOM.
- [ ] UI download bằng Axios blob + kiểm tra content type/error, busy/cancel/retry và cleanup object URL; chạy BE/FE security/export tests; commit `feat: export scoped reports and audit as CSV`.

### LAK-200.11 — Nghiệm thu tích hợp và cập nhật tiến độ (P0)

- **Phụ thuộc:** 200.1–200.10. **Files:** mở rộng `backend/src/test/java/com/lak/moviebooking/e2e/RevenueJourneyE2EIT.java` và test frontend liên quan; cập nhật docs/config/README/task khi contract đổi.
- [ ] Kiểm chứng journey SA tạo mã/phim/rạp → khách preview/checkout retry → quota → verified payment/vé → refund → voucher report → audit/CSV; kiểm tra manager không thể đọc/xuất chéo rạp và unpaid/late payment không bị tính thành vé hợp lệ.
- [ ] Migration từ database rỗng và bản V23 có dữ liệu voucher/redemption/audit/payment/refund thành công; không sửa facts lịch sử, snapshot booking hoặc log cũ. Test fixture dọn dữ liệu theo schema riêng/TRUNCATE test owner, không tắt trigger ở runtime.
- [ ] Chạy bộ kiểm tra chung bên dưới; nghiệm thu desktop/mobile, keyboard, input validation, UTC/Việt Nam, CSV mở được bằng spreadsheet và lỗi mạng/retry. Browser E2E thực tế vẫn cần bổ sung khi tool hiện có chưa bao phủ.
- [ ] Ghi lệnh/kết quả/hạn chế, review diff, chỉ đánh dấu umbrella LAK-200 khi tất cả task đạt; commit `test: cover voucher audit and reporting journeys`.

### Kiểm tra bắt buộc khi triển khai

- Các đường dẫn BE ở task rút gọn từ `backend/src/main/java/com/lak/moviebooking/`; test BE từ `backend/src/test/java/com/lak/moviebooking/`; migration từ `backend/src/main/resources/db/migration/`. Migration V24/V25 là số dự kiến, chọn số tiếp theo nếu repo đã có thêm migration.
- Với mỗi task code: viết test hành vi trước, chạy targeted để xác nhận lỗi mới, implement rồi chạy lại đạt. Trong `backend`, dùng `cmd /c mvnw.cmd -Dtest=ArchitectureTests test` cho boundary/unit; integration dùng `cmd /c mvnw.cmd "-Dit.test=AuditLogWriterIT" verify` (đổi tên/danh sách test theo task); concurrency chạy qua execution Failsafe đã cấu hình.
- Trước nghiệm thu: từ root chạy `.\scripts\dev.ps1 verify` (Docker hoạt động): backend verify gồm compile/unit/integration/concurrency; frontend lint/typecheck/test/build. FE targeted: `npm.cmd test -- src/features/admin/AdminVouchersPage.test.tsx` trong frontend, thay file theo task.
- Review trọng điểm: preview thành công nhưng checkout mất quota; update/restore/redeem cạnh tranh; log UNKNOWN/global bị lộ cho manager; refund khác kỳ/tiền trễ/một ticket nhiều ghế; CSV formula/giới hạn/PII. Mỗi điểm đã gắn test ở task sở hữu.
- Không dùng việc đọc source để tuyên bố CI/test pass. Kiểm tra thực tế, báo phần chưa xác minh; release vẫn phụ thuộc LAK-100–104.

## Backlog chưa đưa vào đợt LAK-200

- [ ] **LAK-201 · P2 — Reconciliation/refund và cảnh báo vận hành nâng cao:** payment/refund retry nền đã có; phần mở rộng là tự động phát hiện sai lệch, xử lý/alert và runbook, không lặp lại LAK-072/074.
- [ ] **LAK-300 · P3 — Thành viên/tích điểm, combo, SMS và giá theo đối tượng.**
- [ ] **LAK-301 · P3 — Chuyển nhượng vé và scanner offline có đồng bộ.**
- [ ] **LAK-302 · P3 — Multi-brand chỉ khi có yêu cầu kinh doanh thực tế.**

## Bằng chứng triển khai đến 2026-10-13

- Nhánh `feat/p0-voucher-audit-security`; 100/200.0/200.1/200.2/200.3/200.4/200.6 đã đạt. 104/200.11 chờ đủ P1 theo yêu cầu user.
- Backend sau 200.2: `cmd /c mvnw.cmd verify` — 49 unit + 116 integration + 22 concurrency, 0 lỗi/skip. Frontend sau 200.3: lint/typecheck/58 test/build đạt; Vitest giới hạn 2 workers để tránh timeout khi chạy đồng thời trên máy hiện tại. Vite còn warning bundle >500 kB.
- Browser QA desktop/mobile chưa chạy được vì phiên này không có browser điều khiển khả dụng; kiểm tra này vẫn nằm trong 200.11.
- RED/GREEN: audit immutability/context, preview scope/quota, terminal restoration/concurrency, production unsafe config/secret leakage, byte upload và client backend transport đã được tái hiện trước sửa.
- 4 lỗi baseline do fixture dùng chung được sửa bằng listener dọn container test; scheduler tắt ở profile test, job được gọi rõ trong test để tránh race.
- npm audit sau vá source-map-js: 0; OSV runtime Tomcat/Jackson đã vá và quét lại 0 advisory ở các tọa độ resolved. Chưa thử Cloudinary thật hoặc triển khai production.

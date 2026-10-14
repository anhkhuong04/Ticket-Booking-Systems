# LAK Movie Ticket Booking — Tiến độ và kế hoạch triển khai

> Cập nhật: 2026-10-14. Đối chiếu `backend/src`, `frontend/src`, migration, test, CI và các tài liệu nghiệp vụ/kiến trúc/UI liên quan trong `docs`.
> Phạm vi LAK-200 do người dùng chọn: quản trị voucher, điều kiện theo phim/rạp, tra cứu audit, breakdown báo cáo và xuất CSV.
> Đã hoàn tất các task P0 nền và LAK-200.2–200.10 trên nhánh `feat/p0-voucher-audit-security` theo yêu cầu 2026-10-13. Nghiệm thu tổng thể (104/200.11) còn mở. `[x]` không thay cho nghiệm thu release.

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
| [x] | LAK-089, 090, 091, 092, 093 | Hủy suất/refund toàn booking, UI refund, vận hành admin; dashboard summary/daily/top movies/alerts. Reports chi tiết bổ sung tại LAK-200.8–200.10. |
| [x] | LAK-200.0–200.10 | Voucher theo phim/rạp, preview/quota lifecycle, audit theo scope và báo cáo/CSV đầy đủ filter. LAK-200.11 đang nghiệm thu bên dưới. |
| [x] | LAK-101 | `RevenueJourneyE2EIT` kiểm thử hành trình qua API; frontend có test component. Chưa có bằng chứng browser E2E đầy đủ. |
| [x] | LAK-210.0 | Nền manager/nhân viên và seed 34 tỉnh/thành; có phòng/ghế, lịch chiếu/giá/voucher và tài khoản demo; giữ dữ liệu lịch sử khi nâng cấp. |

Source còn có customer profile/billing, movie credits, i18n Việt/Anh và home banner có version/soft archive (migration đến V23); đây là phần bổ sung ngoài danh sách task cũ.

## Cinema Detail + Staff Management — phạm vi mới 2026-10-14

**Contract đã chốt:** mỗi chi nhánh có một tài khoản Cinema Manager, chỉ quản lý chi nhánh đó. Nhân viên khác chỉ có hồ sơ nhân sự, không cấp tài khoản đăng nhập.

### LAK-210.0 — Nền dữ liệu và seed 34 chi nhánh

- [x] Migration V28: `cinema_staff` tách identity; `cinema_managers` PK/unique/FK assignment, chặn thêm scope/manager/role trái contract, có khóa cho ghi đồng thời.
- [x] Thay bộ 85 rạp bằng manifest 34 tỉnh/thành; mỗi rạp 3 phòng × 80 ghế, một manager và 4 nhân viên. Bổ sung admin/khách demo, giá/voucher, lịch chiếu trên mọi chi nhánh; password BCrypt và seed chỉ chạy local.
- [x] Nâng dữ liệu cũ an toàn, giữ UUID/lịch sử/snapshot/chỉnh sửa; trùng identity hoặc role/scope mâu thuẫn rollback, không tự nâng quyền. Rạp mẫu dư có tham chiếu giữ INACTIVE; rạp tùy biến giữ nguyên. Nhận diện thêm ba rạp mẫu đời đầu bằng UUID và toàn bộ thông tin gốc.
- [x] Kiểm tra seed mới/chạy lại/nâng cấp/cross-scope/lock/collision và concurrency; áp local, đối chiếu lịch sử và kiểm tra khởi động lại.
- **Kết quả:** root `scripts/dev.ps1 verify` exit 0: BE **59 unit + 172 integration + 24 concurrency = 255**, FE **84 test/30 file**, lint/typecheck/build đạt. Sau bổ sung manifest ba rạp đời đầu, chạy lại 3 unit và 2 IT (seed trống/idempotency + nâng dữ liệu cũ), `package failsafe:integration-test@default failsafe:verify@default` exit 0. Còn 8 lint warning và warning bundle 703 kB đã có sẵn.
- **Local thực tế:** 34 rạp ACTIVE/34 tỉnh thành, 34 manager/34 scope, 136 hồ sơ không đăng nhập. Giữ 3 rạp mẫu có lịch sử ở INACTIVE (37 dòng rạp tổng cộng); 102 phòng/8.160 ghế của bộ seed mới, ngoài 9 phòng/720 ghế lịch sử. Migration V27→V28 đạt; 8 bảng giao dịch/audit giữ nguyên count/fingerprint trước và sau nâng cấp. Khởi động lại lần cuối: 27 bảng danh mục/identity/nhân sự/giá/snapshot/voucher/lịch sử giữ nguyên count/fingerprint.
- **HTTP smoke:** public 34 rạp/34 tỉnh thành; admin thấy 34 active + 3 archived; manager Hà Nội thấy đúng 1 rạp/3 phòng, truy cập TP.HCM trả 403; khách vào admin trả 403. Backend 8081 và frontend 5173 HTTP 200. Không tạo booking/payment SUCCESS/ticket giả; báo cáo giao dịch phát sinh từ luồng sandbox.
- **Evidence local (Git ignored):** `.superpowers/sdd/task-p0/branch-seed-full.log`, `branch-seed-final-targeted.log`, `branch-seed-history-before.txt`/`branch-seed-history-after.txt`, `branch-seed-rerun-before.txt`/`branch-seed-rerun-after.txt`, `branch-seed-http-smoke.json`.
- **Hướng dẫn/dữ liệu giả định:** `docs/BE/local-demo-seed.md`; contract trong `docs/BE/design-systems.md`. Cinema Detail, CRUD nhân viên, cấp manager cho rạp chưa có và tạo rạp theo contract đã triển khai ở LAK-211; chưa có luồng thay manager.

## LAK-211 — Hoàn thiện UX quản trị theo đánh giá 2026-10-14 (đã triển khai, chờ Browser)

- [x] **211.1 — Luồng vận hành:** menu/route theo role; nguồn phim lập lịch dành manager; loading/empty/error/retry, xác nhận và chống gửi trùng; phân trang/lọc thật cho booking/payment/refund/user, giữ API danh sách cũ tương thích.
- [x] **211.2 — Component và thị giác:** page header/gutter, bảng/pagination, button/status/form, contrast; focus dialog và menu mobile, skeleton và responsive. Sidebar nhả focus/scroll khi chuyển desktop; biểu đồ âm/dương chung mốc 0.
- [x] **211.3 — Màn hình:** Cinema Detail và CRUD hồ sơ nhân sự theo chi nhánh; một manager/chi nhánh khi tạo rạp; sơ đồ ghế trực quan với restriction; form bảng giá và preview giá do server quyết định; tra cứu giao dịch chi tiết. V29 thêm version; tạo rạp kèm manager là một transaction, credentials được che khỏi debug rendering.
- [x] **211.4a — Kiểm tra tự động/local:** root `scripts/dev.ps1 verify` exit 0: **60 unit + 194 integration + 31 concurrency = 285 BE**, **98 test/39 file FE**, lint/typecheck/build đạt. Sau sửa fallback array, lint lại exit 0, còn 7 warning cũ; Vite còn warning bundle 754 kB. Targeted cuối 6 unit + 25 IT đạt; local V28→V29 giữ fingerprint 8 bảng lịch sử. HTTP smoke admin/manager/customer, branch/staff/layout/pricing/preview/detail/scope đạt.
- [ ] **211.4b — Browser:** nghiệm thu trực tiếp desktop/mobile 375/768/1024/1280, zoom 200% và keyboard. Inventory tiếp tục `apps=[]/browsers=[]`, IAB không khả dụng; user đã chọn kết nối nhưng chưa có browser điều khiển. Không coi component test/HTTP là nghiệm thu hiển thị. Checklist và bằng chứng: `docs/FE/admin-ux-acceptance.md`. Không đóng LAK-200.11/umbrella cũ.

Tạo commit tính năng sau kiểm tra; giữ thay đổi poster/assets sẵn có của người dùng ngoài commit. Local mới đang chạy ở 5173/8081; vẫn 34 rạp ACTIVE, 34 manager và 136 hồ sơ không đăng nhập.

## Các task MVP còn mở

- [x] **LAK-100 · P0 — Security hardening:** đã sửa các findings review; verify BE 49 unit + 120 IT/concurrency, FE lint/typecheck/42 test/build đạt. Production guard, upload qua backend, rate limit fail closed và dependency patches; actual deploy/provider-account checks thuộc nghiệm thu release.
- [ ] **LAK-102 · P1 — Docker hóa và triển khai:** hiện Compose mới chạy PostgreSQL/Redis; cần image frontend/backend non-root, readiness, migration/rollback và backup/restore. Phụ thuộc LAK-101.
- [ ] **LAK-103 · P1 — Monitoring/runbook:** có health/metrics nền; còn dashboard/cảnh báo hold/payment/refund/outbox và hướng dẫn xử lý sự cố. Phụ thuộc LAK-014, 102.
- [ ] **LAK-104 · P0 — Release candidate:** CI, migration rỗng/nâng cấp, browser E2E, responsive/accessibility/security smoke và rollback. Phụ thuộc LAK-100, 102, 103.

**Ưu tiên lập kế hoạch hiện tại:** LAK-200. Các task release ở trên vẫn còn mở; LAK-200 không chứng minh MVP đã sẵn sàng production.

## LAK-200 · P2 — Voucher và audit/reporting chuyên sâu: implementation plan

- [ ] **LAK-200 — Hoàn thành các task 200.0–200.11 và đạt nghiệm thu bên dưới.**

> Thực hiện theo AGENTS.md và các skill LAK, test theo rủi ro trước implementation. User đã chọn nhánh riêng tại thư mục hiện tại; quota/quyền/tổng tiền 0 được đưa vào canonical spec trước code, sau đó triển khai P0 và 200.2–200.10 theo yêu cầu.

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

- [x] Preview tại C05 hiển thị totals server, mất hiệu lực khi đổi mã/hold; không giữ quota/reset countdown. Booking đã tạo chỉ đọc snapshot. Lỗi quota xác định cho sửa mã/key mới; checkout chưa chắc chắn khóa payload và replay cùng key cả khi GET hold báo hết hạn.
- **Files:** `VoucherEntry.tsx`, `voucherApi.ts`, `voucherCopy.ts`, `SeatSelectionPage.tsx`, mapping lỗi và test. Commit `8c7c193`; sửa feedback sau preview `4f9686e`.
- **Kiểm tra:** mã đúng/sai, stale preview, mất quota, hold expiry, timeout/reload/replay và lỗi riêng tư; full FE đạt 73 test ở đợt cuối.

### LAK-200.6 — Khép kín quota theo lifecycle đã duyệt (P0, hoàn tất)

- [x] Khôi phục tổng/user tối đa một lần khi refund được chấp nhận hoặc booking unpaid hết hạn/hủy suất, chỉ khi mã còn hạn tại mốc hiệu lực. Giữ redemption/restored_at/reason; payment trễ không phát vé hoặc restore lần hai. Lock order voucher → redemption, cùng transaction nghiệp vụ.
- **Files:** booking/payment/refund/voucher application ports/adapters, V26 restoration context. Đã hoàn tất từ đợt P0; không triển khai lại.
- **Kiểm tra:** `VoucherLifecycleConcurrencyIT` 10 test, checkout/payment/refund regression và full BE 218 test đạt.

### LAK-200.7 — Tra cứu audit backend và màn admin (P1, hoàn tất)

- [x] List/detail cùng quyền và filter bounded UTC, stable paging; manager chỉ CINEMA trong assignment, GLOBAL/UNKNOWN chỉ SA. Metadata legacy lọc key/value an toàn; không sửa log hoặc suy diễn quyền từ entity hiện tại.
- [x] Writer có scope snapshot; request audit độc lập xử lý rạp chưa commit bằng UNKNOWN. Hủy suất chỉ khóa showtime để tránh FK deadlock. UI filter URL, detail drawer chỉ đọc, entity link đúng quyền, keyboard/focus/mobile/error/retry.
- **Files:** audit query/controller/ports, các writer nguồn, `AdminAuditPage.tsx`/`auditApi.ts`, route/menu. Commit `e59c822`; BE 196 test và FE 66 test đạt tại commit, toàn bộ regression cuối vẫn đạt.

### LAK-200.8 — Báo cáo breakdown và voucher backend (P1, hoàn tất)

- [x] Breakdown DAY/MOVIE/CINEMA/SHOWTIME, voucher report, scoped movie options và summary dùng chung định nghĩa metric. Net âm hợp lệ; refund-only/capacity-only/zero-fill; discount từ booking snapshot, lifecycle theo redeemedAt/restoredAt. Totals toàn filter, không cộng một trang.
- [x] Application điều phối qua read port module nguồn, REPEATABLE_READ read-only, source batch 500, DAY tối đa 366 aggregate, page tối đa 100 và top-5 heap. Sort date/UUID key ổn định; SQL JOIN xuyên module của summary đã được thay bằng port, gồm alerts.
- **Files:** `ReportQueryService.java`, `ReportingMetricsCollector.java`, DTO/criteria/controller, source ports/adapters và V27. Commit `2b00c5b`. `docs/BE/reporting-query-performance.md` có EXPLAIN trước/sau hai index với 20 rạp/20.000 payment-refund.
- **Kiểm tra:** `cmd /c mvnw.cmd clean verify` — 49 unit + 147 integration + 22 concurrency, 0 lỗi/skip; có concurrent refund snapshot, summary, scope, migration và performance fixture.

### LAK-200.9 — Màn Reports A12 và drill-down (P1, hoàn tất)

- [x] `/admin/reports` cho SA/manager; filter date/cinema/movie/group/tab/page trên URL, chỉ tùy chọn đúng scope. KPI dùng totals server, chart ghi rõ phạm vi trang, bảng semantic; voucher metric có nhãn payment/quota riêng, không occupancy/ROI. Dashboard giữ filter snapshot khi drill-down.
- [x] Giờ Việt Nam/VND/Việt-Anh, loading skeleton, empty/error/retry, keyboard tabs, mobile drawer/focus và table scroll. Cache chỉ giữ khi cùng filter, có nhãn snapshot cũ; 401/403 xóa cache. Không đối chiếu giả tổng một trang với totals.
- **Files:** `AdminReportsPage.tsx`, `ReportBreakdownTable.tsx`, `reportingApi.ts`/copy/tests; App/Shell/Dashboard và docs FE.
- **Kiểm tra:** frontend lint/typecheck/73 test/build đạt; Vite còn warning bundle >500 kB, lint chỉ warning cũ. Browser QA thực tế chưa chạy được vì inventory tool không có browser; nghiệm thu này ở 200.11. CSV ở 200.10.


### LAK-200.10 — CSV báo cáo/audit có giới hạn và truy vết (P1, hoàn tất)

- [x] API export toàn filter với cùng scope/predicate/metric/order của list, một REPEATABLE_READ snapshot. Source batch 500, encode từng row; đúng 10.000 được phép, dòng 10.001 trả 422 trước download. SHOWTIME gom financial facts theo batch để tránh timeout do query riêng từng suất.
- [x] CSV UTF-8 BOM/CRLF/escaping Unicode/comma/quote/newline; formula/control text được vô hiệu, tiền âm vẫn numeric. Audit chỉ scalar allowlist, không đọc metadata JSON/PII; tên file cố định, no-store/nosniff. Rate limit 5/phút/actor, Redis fail closed; timeout nguồn cấu hình 1–30 giây.
- [x] Audit export sau snapshot: actor/filter typed/requestId/status GENERATED hoặc FAILED; count/sizeBytes khi artifact hoàn tất, không xác nhận browser nhận. CINEMA khi filter rạp cụ thể; nhiều rạp ghi GLOBAL chỉ SA tra cứu. UI Axios blob kiểm tra content type/error, busy/cancel/retry, bỏ response cũ và cleanup object URL.
- **Files:** ReportExport/ReportExportSnapshot/ReportExportController, AuditExport/ExportAudit/JdbcAuditQuery, common CSV/config; CsvExportButton/csvDownload và API/pages/tests; docs BE/FE.
- **Kiểm tra:** clean verify đạt 55 unit + 163 integration + 22 concurrency; frontend lint/typecheck/82 test/build đạt. Review thêm timeout chỉ dành export; không thay contract timeout API khác. Browser/spreadsheet thực tế thuộc 200.11. Commit `feat: export scoped reports and audit as CSV`.

### LAK-200.11 — Nghiệm thu tích hợp và cập nhật tiến độ (P0, đang nghiệm thu)

- **Phụ thuộc:** 200.1–200.10. **Files:** mở rộng `backend/src/test/java/com/lak/moviebooking/e2e/RevenueJourneyE2EIT.java` và test frontend liên quan; cập nhật docs/config/README/task khi contract đổi.
- [x] `RevenueJourneyE2EIT`: SA tạo phim/rạp/phòng/ghế/suất/voucher qua HTTP → preview không giữ quota/gia hạn → checkout/webhook/refund retry → một redemption/ticket/refund → report/audit/CSV. Scope list/detail/export và requestId được đối chiếu; unpaid/late không có vé VALID. Late SUCCESS vẫn là financial fact theo contract, không là ghế SOLD.
- [x] `VoucherAuditReportingMigrationIT`: schema rỗng và V23 có đủ voucher/redemption/audit/payment/refund/ticket; so sánh nội dung 17 bảng và snapshot trước/sau, không backfill log cũ; validate checksum, trigger/constraint/index. Fixture dùng schema UUID/TRUNCATE test owner, không tắt trigger.
- [x] `ReportingAuditJourney.test.tsx`: ghép page/API/CSV adapter thật, thay HTTP/download; Reports → audit/detail, giờ Việt Nam/net âm, keyboard/focus, export đầy đủ filter, JSON lỗi không tải file và retry giữ predicate. Thêm `scripts/verify-acceptance-csv.py` để đọc ba response CSV thực độc lập.
- [ ] Chạy bộ kiểm tra chung bên dưới; nghiệm thu desktop/mobile, keyboard, input validation, UTC/Việt Nam, CSV mở được bằng spreadsheet và lỗi mạng/retry. Browser E2E thực tế vẫn cần bổ sung khi tool hiện có chưa bao phủ.
- [ ] Ghi lệnh/kết quả/hạn chế, review diff, chỉ đánh dấu umbrella LAK-200 khi tất cả task đạt; commit `test: cover voucher audit and reporting journeys`.
- **Đã đạt ngày 2026-10-14:** `.\scripts\dev.ps1 verify` exit 0 — 56 unit + 166 integration + 22 concurrency BE, 84 test FE; lint/typecheck/build đạt. `python scripts/verify-acceptance-csv.py` exit 0, ba artifact đúng encoding/cột/dòng/signed money/allowlist. Bộ test và bằng chứng tự động được commit riêng; checkbox nghiệm thu tổng thể vẫn mở.
- **Bằng chứng/checklist:** `docs/BE/voucher-audit-reporting-acceptance.md`. Nghiệm thu browser/spreadsheet thực tế đang chờ công cụ: native pipe không có, browser inventory rỗng; đã đề xuất Opera Browser Connector nhưng chưa xác nhận kết nối. Không đánh dấu hoàn tất 200.11/umbrella bằng component test hoặc CSV parser.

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

## Bằng chứng triển khai đến 2026-10-14

- LAK-200.11 tự động: root `scripts/dev.ps1 verify` đạt 244 test BE và 84 test FE, exit 0; CSV parser độc lập đạt ba artifact HTTP. E2E có admin CRUD → preview/checkout/webhook/refund retry → report/audit/export, scope và tracing; migration V23 giữ nguyên 17 bảng lịch sử. Chi tiết/checklist tại `docs/BE/voucher-audit-reporting-acceptance.md`.
- Local UI/health đã chạy ở 5173/8081, cả hai HTTP 200. Computer Use vẫn thiếu native pipe; in-app browser/Chrome không khả dụng và không document session/engine spreadsheet. User đã chọn kết nối công cụ; Opera Browser Connector chưa được xác nhận kết nối. 200.11 và umbrella chưa hoàn tất trước nghiệm thu browser/spreadsheet thực tế.

- Nhánh `feat/p0-voucher-audit-security`; 100/200.0–200.10 đã đạt. 104/200.11 chờ nghiệm thu tổng thể; chưa đánh dấu umbrella LAK-200.
- Backend cuối đợt CSV: `cmd /c mvnw.cmd clean verify` — 55 unit + 163 integration + 22 concurrency, 0 lỗi/skip. Sau chỉnh sửa cuối, `cmd /c mvnw.cmd "-Dtest=GlobalApiExceptionHandlerTests,ArchitectureTests" test` — 15 test đạt, exit 0. Frontend `npm run lint && npm run typecheck && npm test && npm run build` — 82 test đạt, exit 0; Vitest giới hạn 2 workers. Vite còn warning bundle >500 kB và 8 lint warning cũ.
- Browser QA desktop/mobile chưa chạy được vì phiên này không có browser điều khiển khả dụng; kiểm tra này vẫn nằm trong 200.11.
- RED/GREEN: audit immutability/context, preview scope/quota, terminal restoration/concurrency, production unsafe config/secret leakage, byte upload và client backend transport đã được tái hiện trước sửa.
- 4 lỗi baseline do fixture dùng chung được sửa bằng listener dọn container test; scheduler tắt ở profile test, job được gọi rõ trong test để tránh race.
- npm audit sau vá source-map-js: 0; OSV runtime Tomcat/Jackson đã vá và quét lại 0 advisory ở các tọa độ resolved. Chưa thử Cloudinary thật hoặc triển khai production.

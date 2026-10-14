# LAK-200.11 — Nghiệm thu voucher, audit và reporting

Ngày thực hiện: 2026-10-14. Nhánh: `feat/p0-voucher-audit-security`.

Kết quả tự động: `.\scripts\dev.ps1 verify` exit 0 — backend 56 unit + 166 integration + 22 concurrency, không lỗi/skip; frontend 84 test, lint/typecheck/build đạt. `python scripts/verify-acceptance-csv.py` exit 0, cả ba artifact đạt. Lint còn 8 warning cũ; Vite cảnh báo bundle 703 kB. Log local tại `.superpowers/sdd/task-p0/acceptance-final.log` (ignored).

Môi trường local đã khởi động: `http://localhost:5173` và `http://localhost:8081/actuator/health` đều trả HTTP 200. Đây là readiness smoke, chưa phải bằng chứng render/interaction browser. PostgreSQL/Redis Compose được giữ chạy; không xóa volume.

## Phạm vi và bằng chứng tự động

| Tiêu chí | Bằng chứng |
| --- | --- |
| SA tạo phim, rạp, phòng/ghế, suất và mã giới hạn phim AND rạp | `RevenueJourneyE2EIT.scopedVoucherJourneyRetainsFinancialHistoryThroughRetryRefundAuditAndCsv`: tạo qua HTTP; chỉ role/assignment của tài khoản test được chuẩn bị trực tiếp trong DB. |
| Preview không giữ quota hoặc gia hạn hold | Preview 20.000 VND trên subtotal 90.000; total 70.000. So sánh expiresAt trước/sau; usageCount/redemption vẫn 0. |
| Checkout retry không tạo thêm booking/redemption | Gửi lại cùng key/payload; cùng booking ID, một booking, một redemption, quota tổng bằng 1. |
| Chỉ verified payment phát hành vé | Trước webhook chưa có vé; webhook hợp lệ gửi hai lần vẫn chỉ một vé VALID. |
| Refund retry khôi phục quota một lần | Cùng refund ID; job lần hai không xử lý thêm. Snapshot discount vẫn 20.000, lịch sử redemption/restoration giữ nguyên; vé CANCELLED. |
| Financial facts và quota lifecycle độc lập | Báo cáo trước thanh toán không có paidBookings; sau thanh toán gross 70.000; sau refund gross/refunded 70.000, net 0; discountGranted 20.000, redemption/restoration 1/1. |
| Không coi late payment là vé hợp lệ | Journey cũ được mở rộng: late SUCCESS ở PAYMENT_REVIEW không có ticket, soldSeats=0. Gross/bookings/seatsSold vẫn phản ánh tiền đã xác minh theo contract, không phải số vé VALID. |
| Audit và CSV cùng scope, filter và tracing | Manager thấy VOUCHER_REDEEMED/QUOTA_RESTORED, không thấy VOUCHER_CREATED GLOBAL; requestId nối checkout/refund và export GENERATED. List/detail/export chéo rạp bị từ chối. |
| UI báo cáo đến audit và download qua boundary thật | `ReportingAuditJourney.test.tsx` dùng page/API/CSV adapter thật, thay HTTP/download browser. Giữ filter đầy đủ, bỏ page/size, hiển thị net âm và giờ Việt Nam, drawer dùng Enter/Escape và trả focus; JSON 422 không tải file, retry cùng predicate. |
| Database rỗng và nâng cấp V23 | `VoucherAuditReportingMigrationIT`: Flyway migrate/validate, không pending; trigger/constraint/index có mặt. So sánh nội dung 17 bảng trước/sau, bỏ riêng các cột mới được thêm; không sửa snapshot, financial facts, redemption/restoredAt hay audit metadata cũ. Audit cũ UNKNOWN, không suy diễn rạp; UPDATE/DELETE vẫn bị trigger từ chối. |
| Giới hạn, snapshot và CSV encoding | `ReportExportIT`, `AuditExportIT`, `ReportingSnapshotIT`, `CsvEncoderTests`: 10.000/10.001, scope, một snapshot, timeout/rate limit, Unicode/comma/quote/newline/formula và tiền âm. |

Fixtures chỉ dùng PostgreSQL/Redis Testcontainers. Migration chạy trong schema test UUID riêng và DROP schema bằng test owner; fixture chung dùng TRUNCATE test owner. Không tắt trigger, không sửa database local/production.

## Tái lập kiểm tra

Tại root, Docker đang chạy và JDK 21 có sẵn:

```powershell
.\scripts\dev.ps1 verify
python .\scripts\verify-acceptance-csv.py
```

Targeted backend trong `backend`:

```powershell
cmd /c mvnw.cmd "-Dit.test=RevenueJourneyE2EIT,VoucherAuditReportingMigrationIT" test-compile failsafe:integration-test failsafe:verify
```

Targeted frontend trong `frontend`:

```powershell
npm.cmd test -- src/features/admin/ReportingAuditJourney.test.tsx
```

CSV response HTTP thực của fixtures được lưu tại `backend/target/acceptance/` (ignored):

- `voucher-journey.csv`: một voucher, paid/refund 70.000, discount 20.000, lifecycle 1/1.
- `audit-journey.csv`: hai sự kiện quota cùng rạp; chỉ chín cột scalar allowlist.
- `report-security.csv`: hai suất, label Unicode chứa dấu phẩy/quote/newline/formula text; net -100000 là numeric text.

Script Python đọc bằng parser CSV strict độc lập, kiểm tra BOM/CRLF, số cột/dòng, số nguyên có dấu và literal text. Đây là kiểm tra format/round-trip; chưa chứng minh hành vi Excel/LibreOffice hoặc browser download thật.

## Nghiệm thu giao diện và spreadsheet thực tế

Phần này cần browser/Computer Use hoặc một phiên spreadsheet truy cập được. Kết nối chưa được xác nhận tại thời điểm lập bằng chứng: native pipe không khả dụng, inventory browser rỗng; in-app browser báo không khả dụng. Không có document session và engine artifact spreadsheet trong runtime hiện tại. Opera Browser Connector đã được đề xuất, chưa coi là kết nối thành công.

- [ ] Browser desktop 1440×900 và mobile 390×844: quản trị voucher với validation, preview/checkout retry, tabs/filter/report drill-down, audit detail, hủy/retry export; không có horizontal overflow ngoài bảng chủ động cuộn.
- [ ] Chỉ dùng keyboard: tab/focus rõ, Enter/Space kích hoạt, tablist Arrow/Home/End, drawer khóa focus, Escape đóng và trả focus. Không dùng màu làm tín hiệu duy nhất.
- [ ] Thời gian: audit `2026-10-13T17:30:00Z` hiển thị `14/10/2026 00:30` theo Việt Nam. Date filter báo cáo bao gồm hai đầu; audit `[from,to)`.
- [ ] Network: response JSON 422/429/503 không được tải thành CSV; busy chặn submit trùng, cancel/đổi filter không tải response cũ, retry dùng filter đã áp dụng.
- [ ] Mở ba CSV ở trên bằng Excel/LibreOffice qua import UTF-8, delimiter comma: đủ cột/dòng; Unicode/quote/newline đúng; formula là text, net -100000 là số âm; không metadata JSON/email/phone/QR/signature.

Chỉ đánh dấu hoàn tất LAK-200.11 và umbrella LAK-200 khi cả bằng chứng tự động và checklist thực tế ở trên đạt. LAK-102/103/104, production deployment, provider thật và release acceptance vẫn là phạm vi riêng.

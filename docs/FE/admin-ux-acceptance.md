# Nghiệm thu cải thiện quản trị — LAK-211

Ngày triển khai: 2026-10-14. Phạm vi gồm luồng vận hành, component chung, Cinema Detail/nhân viên, sơ đồ ghế, giá và chi tiết giao dịch.

## Thay đổi đã triển khai

| Nhóm | Hành vi |
| --- | --- |
| Quyền | Manager không thấy catalog/tài khoản; lập lịch lấy metadata phim từ endpoint riêng. Backend kiểm tra role và cinema scope. |
| Danh sách | Booking/payment/refund/user dùng count/page từ server, vượt được giới hạn 200 dòng cũ; URL giữ bộ lọc. Retry refund không phụ thuộc trang hiện tại. |
| Trạng thái | Loading/empty/error/retry tách biệt; lỗi an toàn, xác nhận trước thao tác ảnh hưởng dữ liệu; chống gửi trùng cho các form mới. |
| Thị giác | Gutter 16/24/32, nội dung tối đa 1280, một H1, tiêu đề 28/32, bảng có padding/sticky header/scroll độc lập, số tiền căn phải. Token chữ phụ và viền control tăng tương phản; trạng thái có nhãn. |
| Bàn phím/mobile | Dialog giữ/khôi phục focus, Escape/Tab; sidebar mobile nhả focus/scroll khi chuyển desktop. Bộ lọc mobile dùng drawer; dialog theo chiều cao viewport động; giảm chuyển động theo thiết lập hệ điều hành. |
| Chi nhánh | Tổng quan/phòng/nhân viên, manager đúng chi nhánh; tạo rạp và manager cùng transaction; email trùng rollback, không nâng quyền tài khoản có sẵn. |
| Nhân viên | Hồ sơ riêng, không có tài khoản. Mã bất biến; thay trạng thái có xác nhận; optimistic version chống ghi đè, giữ bản nháp khi lỗi. |
| Phòng/ghế | Sơ đồ theo hàng/số; cặp đôi nguyên tử; bản nháp/hoàn tác/xác nhận rời trang; phòng có suất chỉ đọc. Lỗi lưu chưa chắc chắn yêu cầu tải lại. Backend khóa phòng để tuần tự hóa với tạo suất. |
| Giá | Form thay prompt; phân biệt bảng giá hệ thống/chi nhánh; preview do server tính với cùng resolver tạo suất, có nguồn giá và mốc thời gian; không giữ giá. |
| Giao dịch/audit | Drawer chỉ đọc ghế/giá snapshot, totals, lịch sử payment/refund và trạng thái vé; không QR/signature/raw payload. Audit hiện tên rạp và UUID ngắn; đầy đủ ID ở detail. Biểu đồ âm/dương dùng chung mốc 0. |

POST tạo cinema bổ sung trường manager bắt buộc; các client tạo cinema cần gửi contract mới. API list legacy được giữ. Không thêm dependency. V29 chỉ thêm version mặc định 0 cho hồ sơ nhân viên.

## Bằng chứng tự động

- Backend targeted: ArchitectureTests/CinemaRequestPrivacyTests và CinemaBranchStaffIT/OperationsSearchIT/ShowtimePricePreviewIT/RevenueJourneyE2EIT: 6 unit + 25 integration, đạt. Có scope, rollback, privacy, lookup refund ngoài 200 dòng và hành trình tài chính.
- Concurrency: CinemaAdministrationConcurrencyIT cùng bộ hiện có đã đạt 31 test ở lượt tổng đầu; chứng minh một manager khi cấp đồng thời, một version nhân viên thắng và tạo suất chờ transaction sơ đồ.
- Root `scripts/dev.ps1 verify` lượt cuối exit 0: **60 unit + 194 integration + 31 concurrency = 285 BE**, **98 test/39 file FE**; lint/typecheck/build đạt. Lint lại sau chỉnh fallback array exit 0 (7 warning cũ), Vite còn warning bundle 754 kB.
- Local đã nâng V28 → V29, backend 8081/frontend 5173. Có 34 rạp ACTIVE, 34 manager và 136 hồ sơ version 0. Tám bảng bookings/booking_items/payments/refunds/tickets/showtime_prices/showtime_seats/audit_logs có count/fingerprint không đổi sau migration và khởi động.
- HTTP smoke qua tài khoản seed: manager Hà Nội thấy 1 rạp/3 phòng/240 ghế/4 nhân viên; layout chỉ đọc; preview 3 loại ghế từ bảng giá hệ thống; cross-scope/catalog/users bị từ chối; admin mở chi tiết đơn được. Không tạo thêm rạp/nhân viên/giao dịch trong local QA.
- Artifact Git ignored: `.superpowers/sdd/task-p0/admin-ux-{full-rerun,final-targets,fe-final,fe-build}.log`, `admin-ux-history-{before,after}.txt`, `admin-ux-http-smoke.json`. Không đưa token/password hoặc nội dung HTTP khách hàng vào báo cáo bằng chứng.

Lượt tổng đầu phát hiện fixture E2E cũ cấp manager thứ hai cho cinema đã được provision. Fixture đã dùng manager được chỉ định và chạy lại đạt; không nới constraint. Một lượt FE chạy song song BE gặp timeout khởi động worker; lượt chạy tuần tự đã đạt.

## Browser cần nghiệm thu trực tiếp

Ở đợt 2026-10-14, browser trả inventory rỗng và IAB không khả dụng. Người dùng đã chọn kết nối công cụ nhưng phiên hiện tại chưa có browser điều khiển. Component test/HTTP smoke không được coi là nghiệm thu hiển thị.

- [ ] Desktop 1280 và 1024: sidebar, tiêu đề/gutter, bảng sticky, scroll, dialog; dữ liệu dài và bảng nhiều cột.
- [ ] Tablet 768 và mobile 375: menu/filter drawer, card một cột, bảng/sơ đồ cuộn trong vùng, nút 44px, không tràn toàn trang.
- [ ] Zoom 200%, bàn phím Tab/Shift+Tab/Escape, focus về trigger; mở menu mobile rồi đổi sang desktop.
- [ ] Staff create/edit/status/conflict/reload, chuyển rạp trong phạm vi, lưu lỗi giữ dữ liệu; manager không có điều khiển cấp tài khoản.
- [ ] Sơ đồ nhiều hàng/ghế đôi, bản nháp/hoàn tác, đổi phòng, lỗi tải/lưu, phòng chỉ đọc; tọa độ ghế khớp nhãn.
- [ ] Preview giá/override, form tạo/hủy suất và lỗi trùng phòng; bảo toàn filter và hiển thị giờ Việt Nam.
- [ ] Network chậm/offline/retry, danh sách rỗng, trang cuối sau dữ liệu thay đổi; chi tiết đơn/audit và biểu đồ doanh thu âm.

Nghiệm thu này tách khỏi LAK-200.11 về browser/spreadsheet của voucher/report/audit; không tự đóng checklist cũ.

## Nghiệm thu staging ngày 2026-12-06

- Chrome chạy trên staging HTTPS riêng, với fixture và tài khoản theo vai trò. Quản trị hệ thống mở được danh sách voucher, báo cáo và chi tiết audit. Manager chỉ thấy rạp được gán, truy cập dữ liệu nhân sự rạp khác trả 403.
- Màn chi nhánh/nhân viên không tràn viewport tại 1280, 1024, 768 và 375 px. Manager tạo hồ sơ, xác nhận đổi trạng thái, gặp 409 khi hồ sơ được sửa ở phiên khác, giữ bản nháp và tải phiên bản mới. Bộ lọc báo cáo mobile và drawer chi tiết audit đóng bằng Escape và trả focus về nút mở. Tab/Shift+Tab giữ focus trong drawer. Kiểm tra thêm audit ở viewport hiệu dụng 640 px để đối chiếu reflow của trang 1280 px khi phóng 200%.
- Form suất chiếu hiển thị preview giá ghi đè từ backend. Backend trả 409 khi tạo suất trùng phòng. Các ca chi tiết của sơ đồ ghế, trạng thái tải chậm và danh sách biên tiếp tục được theo dõi trong checklist release.

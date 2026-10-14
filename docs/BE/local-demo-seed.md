# Seed local — 34 chi nhánh và nhân sự

## Contract và phạm vi

- Một chi nhánh mẫu cho mỗi tỉnh/thành: 34 rạp, 102 phòng, 8.160 ghế; mỗi phòng có 60 STANDARD, 10 VIP và 10 COUPLE (5 cặp).
- Một tài khoản `CINEMA_MANAGER`/rạp, scope đúng rạp, không có role bổ sung. Bảng `cinema_managers` liên kết tới `staff_cinema_assignments`; PK/unique/FK và trigger bảo vệ đăng ký/scope/cấp role đồng thời.
- Bốn hồ sơ nhân viên/rạp (136): quầy vé, hướng dẫn/soát vé, kỹ thuật chiếu, chăm sóc khách. Không có user ID, email đăng nhập, mật khẩu hay role; không seed `TICKET_STAFF`.
- `cinema` sở hữu hồ sơ nhân viên/phòng/ghế; `identity` sở hữu tài khoản và registry manager. Bootstrap JDBC liên module chỉ ở package `demo`, chạy local; API nghiệp vụ sau này phải qua application ports.
- Tên rạp, địa chỉ và nhân sự đều hư cấu, có chữ “mẫu”; địa chỉ không được coi là địa chỉ vận hành thật. Danh mục 34 tỉnh/thành theo [thông tin Chính phủ về 34 đơn vị cấp tỉnh](https://xaydungchinhsach.chinhphu.vn/chi-tiet-34-don-vi-hanh-chinh-cap-tinh-tu-12-6-2025-119250612141845533.htm). Manifest: `backend/src/main/resources/demo/lak-branches.json`.

## Dữ liệu dùng được trên toàn hệ thống

| Nhóm | Bộ seed mới trên database trống |
| --- | --- |
| Phim/thể loại | Giữ metadata phim từ `cgv-movies.json` (ít nhất 35 phim); không thay media đã quản trị |
| Rạp/phòng/ghế | 34/102/8.160, timezone `Asia/Ho_Chi_Minh` |
| Tài khoản | 34 manager + 1 SUPER_ADMIN + 1 CUSTOMER; mật khẩu BCrypt |
| Nhân viên | 136 hồ sơ; mã `DEMO-{provinceKey}-{1..4}`, ngày vào làm mẫu 2026-01-01 |
| Giá | Profile hệ thống; STANDARD 90.000, VIP 120.000, COUPLE 180.000 VND/ghế |
| Suất chiếu | 876 suất, 2.628 snapshot giá, 70.080 snapshot ghế |
| Voucher | `DEMO10`: 10% toàn hệ thống; `DEMOHANOI20`: 20% chỉ Hà Nội; `DEMOINACTIVE`: mẫu ngừng hoạt động. Tối đa 50.000 VND, đơn tối thiểu 90.000, quota 1.000 và 5 lần/user; không đặt ngày hết hạn |

Hà Nội, Đà Nẵng, TP.HCM có 14 ngày × 4 suất/ngày/phòng (08:30, 12:30, 16:30, 20:30). 31 rạp còn lại có 2 ngày × 2 suất/ngày/phòng (12:30, 20:30). Ngày tính theo `Clock` tại Việt Nam; thời điểm lưu UTC. Suất đã qua giờ đóng bán sẽ không đặt được. Khởi động vào ngày mới thêm ngày còn thiếu, không xóa lịch cũ; số lượng có thể tăng theo thời gian. Lịch xung đột do người dùng tạo được bỏ qua.

Seed tạo danh mục và tài khoản để chạy luồng thực. Booking/payment/refund/ticket/report giao dịch và audit nghiệp vụ phát sinh qua API/sandbox; không chèn payment SUCCESS, vé hoặc doanh thu giả. Banner/media quản trị sẵn có được giữ nguyên.

## Khởi động và đăng nhập

1. Dùng `.env` theo `.env.example`, `DEMO_SEED_ENABLED=true`; chạy `.\scripts\dev.ps1 up`, rồi `.\scripts\dev.ps1 backend`.
2. Local mặc định dùng password **`local-manager-demo-2026`**, có thể thay `DEMO_MANAGER_PASSWORD` trước lần chạy đầu. Biến này áp dụng cho cả 36 tài khoản demo; không đặt password thật vào Git. Yêu cầu 12 ký tự trở lên, tối đa 72 byte UTF-8.
3. Admin: `admin@lak.example`; khách: `customer@lak.example`; manager: `manager.{provinceKey}@lak.example`, ví dụ `manager.ha-noi@lak.example`, `manager.ho-chi-minh@lak.example`. `provinceKey` nằm trong manifest 34 chi nhánh.
4. Manager chỉ thấy/thao tác rạp được gán. Cinema Detail `/admin/cinemas/:id` có Tổng quan/Phòng & ghế/Nhân viên; hồ sơ không đăng nhập được tạo/sửa/đổi trạng thái theo scope và version. Tạo chi nhánh mới bởi SA phải kèm một manager; không đổi tài khoản khách hàng thành manager. Chi tiết tại contract LAK-211 trong `design-systems.md`.

Generator chỉ chạy khi có profile `local`, không có `prod`/`test`, và flag bật. Migration V28 chỉ tạo schema/constraint; không chứa tài khoản/mật khẩu. Database production không được bật seed.

## Chạy lại và chuyển từ 85 rạp

- Toàn bộ bootstrap trong một transaction, có advisory transaction lock chống hai instance seed đồng thời. ID ổn định theo namespace `lak-demo`; chạy lại không tạo trùng.
- Giữ UUID các rạp được chọn từ manifest cũ, đặc biệt ba rạp có lịch chiếu. Chỉ đổi tên/địa chỉ/tỉnh khi cả ba trường còn khớp chính xác dữ liệu mẫu cũ.
- `cgv-cinemas.json` chỉ còn là manifest nhận diện seed cũ; không tạo lại 85 rạp. Rạp mẫu dư không có FK tham chiếu được xóa; có phòng, assignment, voucher hoặc lịch sử/audit thì chuyển INACTIVE. Rạp tự tạo hoặc đã đổi thông tin được giữ. Do đó database đang có dữ liệu riêng/lịch sử có thể có hơn 34 dòng rạp; bộ seed mới vẫn đúng 34 rạp.
- `legacy-lak-cinemas.json` nhận diện ba rạp mẫu đời đầu (Quận 1, Cầu Giấy, Hải Châu) bằng UUID và toàn bộ tên/địa chỉ/tỉnh gốc; áp cùng quy tắc xóa nếu không tham chiếu, archive nếu có lịch sử. Không nhận diện theo tên gần giống hoặc theo tỉnh.
- Không reset mật khẩu, trạng thái khóa, role đã thu hồi, phòng/ghế đã sửa, voucher đã quản trị hay snapshot suất chiếu cũ. Layout ghế mặc định chỉ sinh khi tạo phòng mới. Email trùng với user khác hoặc manager/scope mâu thuẫn làm rollback toàn bộ seed, không nâng quyền tài khoản cũ. Đặt `DEMO_SEED_ENABLED=false` để vận hành dữ liệu đã tùy biến rồi rà soát assignment thủ công.
- Không reset database/volume, không xóa booking/payment/ticket/audit để đạt số 34.

## Kiểm tra

`LocalDemoDataSeederTests`: tắt seed, loại trừ profile, giới hạn password. `LocalDemoDataSeederIT`: số lượng/idempotency, BCrypt, đăng nhập HTTP và cross-scope, khóa tài khoản, giữ chỉnh sửa/snapshot, nâng từ 85 rạp, rollback khi trùng identity và role đã thu hồi. `CinemaManagerScopeConcurrencyIT`: đăng ký manager cạnh tranh với thêm scope/cấp role, chỉ một writer được commit.

Chạy từ `backend`: `cmd /c mvnw.cmd verify`; hoặc cả hệ thống: `.\scripts\dev.ps1 verify`. Kết quả thực tế của lần triển khai được cập nhật trong `task.md`.

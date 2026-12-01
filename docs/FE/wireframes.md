# LAK — Wireframes Specification

> **Phiên bản:** 1.1<br>
> **Phạm vi:** Customer website, Staff scanner và Admin console  
> **Tài liệu liên quan:** `docs/overview.md`, `docs/BE/design-systems.md`, `docs/FE/ui-ux.md`, `task.md`
> **Mục tiêu:** Cung cấp layout contract đủ rõ để stakeholder hình dung sản phẩm và coding agent triển khai UI mà không phải tự suy diễn bố cục chính.

---

# 1. Mục đích tài liệu

`wireframes.md` mô tả **cấu trúc không gian và thứ tự nội dung** của các màn hình LAK.

Tài liệu này tập trung vào:

- information hierarchy;
- vị trí các vùng nội dung;
- CTA chính;
- navigation;
- responsive transformation;
- loading / empty / error / conflict state;
- relationship giữa các component.

Tài liệu này **không phải visual mockup pixel-perfect**.

Các chi tiết sau phải lấy từ `docs/FE/ui-ux.md`:

- màu sắc;
- typography;
- spacing;
- radius;
- shadow;
- motion;
- accessibility;
- component state;
- content guideline.

Các trạng thái nghiệp vụ phải lấy từ backend/system design tại `docs/BE/design-systems.md`.

---

# 2. Nguyên tắc sử dụng wireframe

## 2.1. Wireframe là layout contract

Coding agent được phép điều chỉnh:

- khoảng cách nhỏ;
- cách wrap text;
- kích thước responsive chi tiết;
- alignment vi mô;

nhưng không được tự ý thay đổi:

- hierarchy;
- CTA chính;
- thứ tự block;
- vị trí critical state;
- luồng navigation;
- booking/payment semantics.

## 2.2. Backend là source of truth

Wireframe không quyết định:

- seat availability;
- price;
- hold deadline;
- booking status;
- payment status;
- refund status;
- ticket validity.

Frontend chỉ render state nhận từ backend.

## 2.3. Mobile không phải desktop thu nhỏ

Khi chuyển xuống mobile:

- sidebar có thể thành bottom sheet;
- filter row có thể thành drawer;
- table có thể thành horizontal scroll hoặc card list;
- CTA quan trọng có thể sticky bottom;
- seat map phải hỗ trợ pan/zoom.

Không được ẩn critical information chỉ để tiết kiệm diện tích.

---

# 3. Ký hiệu wireframe

```text
[Button]                 CTA / button
[Input________________]  input
[Select ▼]               select
[Tab]                    tab
[Chip]                   chip
[Card]                   card
[Badge]                  badge
[...]                     content repeated
▼                         dropdown
← →                       navigation
```

Container:

```text
┌──────────────┐
│              │
└──────────────┘
```

Hai cột:

```text
┌──────────────────────┬───────────────┐
│ Main                 │ Sidebar       │
└──────────────────────┴───────────────┘
```

---

# 4. Global Shell

## 4.1. Customer Desktop Shell

```text
┌────────────────────────────────────────────────────────────────────────────┐
│ LAK      Phim      Rạp      [Tìm kiếm...]       Vé của tôi      Tài khoản │
├────────────────────────────────────────────────────────────────────────────┤
│                                                                            │
│                         PAGE CONTENT                                       │
│                                                                            │
├────────────────────────────────────────────────────────────────────────────┤
│ Footer                                                                     │
└────────────────────────────────────────────────────────────────────────────┘
```

Khi đã đăng nhập, `Tài khoản` là trigger có icon và chevron. Menu chỉ gồm:

```text
┌──────────────────┐
│ Dashboard        │
│ Đăng xuất        │
└──────────────────┘
```

Dashboard route theo role: customer `/me`, ticket staff `/staff`, manager/admin `/admin`.

### Rules

- Header sticky nhẹ.
- Container tối đa `1200–1280px`.
- Chi nhánh hiện tại có thể hiển thị gần logo/search nếu context yêu cầu.
- Footer không xuất hiện trong booking flow nếu làm giảm không gian cần thiết trên mobile.

## 4.2. Customer Mobile Shell

```text
┌──────────────────────────────┐
│ LAK        Search   Ticket ☰ │
├──────────────────────────────┤
│                              │
│         PAGE CONTENT         │
│                              │
├──────────────────────────────┤
│ optional sticky action       │
└──────────────────────────────┘
```

## 4.3. Admin Desktop Shell

```text
┌──────────────────┬───────────────────────────────────────────────────────┐
│ LAK ADMIN        │ Topbar                                                │
│                  ├───────────────────────────────────────────────────────┤
│ Dashboard        │                                                       │
│ Phim             │                                                       │
│ Rạp & phòng      │                  PAGE CONTENT                         │
│ Suất chiếu       │                                                       │
│ Bảng giá         │                                                       │
│ Booking          │                                                       │
│ Thanh toán       │                                                       │
│ Hoàn tiền        │                                                       │
│ Voucher          │                                                       │
│ Người dùng       │                                                       │
│ Báo cáo          │                                                       │
│                  │                                                       │
└──────────────────┴───────────────────────────────────────────────────────┘
```

Sidebar khoảng `240px`.

## 4.4. Staff Mobile Shell

```text
┌──────────────────────────────┐
│ LAK Staff       Cinema A     │
├──────────────────────────────┤
│                              │
│         PAGE CONTENT         │
│                              │
├──────────────────────────────┤
│ Scanner | Lookup | History   │
└──────────────────────────────┘
```

---

# 5. Customer Flow Overview

```text
C01 Home
   ↓
C02 Movie List
   ↓
C03 Movie Detail
   ↓
C04 Showtime Selection
   ↓
C05 Seat Selection
   ↓
C06 Checkout
   ↓
External Payment
   ↓
C07 Payment Result
   ↓
C08 My Tickets
   ↓
C09 Booking Detail
   ↓
C10 Refund Request
```

Account flow:

```text
C16 User Dashboard
   ├── C08 My Tickets
   ├── C17 Booking History
   │      └── C09 Booking Detail
   │             └── C10 Refund Request
   └── C15 Profile
```

Auth có thể xen vào trước bước protected:

```text
C11 Login
C12 Register
C13 Forgot Password
C14 Reset Password
```

---

# 6. C01 — Home

**Hero banner:** lấy banner đã xuất bản từ API; mỗi slide gồm ảnh ngang hoặc video trailer bên phải, tên phim và CTA bên trái, nút chuyển ở hai cạnh và chỉ báo slide phía dưới. Video có controls; carousel dừng khi phát. Không có banner hợp lệ thì bỏ hero. Trên mobile, ảnh/video và CTA vẫn nằm trong khung hero, không gây tràn ngang.


## 6.1. Mục tiêu

- Giúp user biết phim nổi bật.
- Bắt đầu booking nhanh.
- Khám phá phim đang chiếu / sắp chiếu.
- Xem các chi nhánh.

## 6.2. Desktop

```text
┌────────────────────────────────────────────────────────────────────────────┐
│ Header                                                                     │
├────────────────────────────────────────────────────────────────────────────┤
│                                                                            │
│  HERO FEATURED MOVIE                                      Featured Poster  │
│                                                                            │
│  MOVIE TITLE                                                ┌───────────┐  │
│  T16 · Action · 125 phút                                    │           │  │
│  Short description...                                       │  POSTER   │  │
│                                                            │           │  │
│  [Đặt vé]   [Xem trailer]                                   └───────────┘  │
│                                                                            │
├────────────────────────────────────────────────────────────────────────────┤
│  ĐẶT VÉ NHANH                                                              │
│                                                                            │
│  [Chọn phim ▼] [Chọn rạp ▼] [Chọn ngày ▼]                 [Tìm suất chiếu]│
├────────────────────────────────────────────────────────────────────────────┤
│  PHIM   Đang chiếu / Sắp chiếu                                Xem tất cả → │
│                                                                            │
│  [ Movie ]   [ Movie ]   [ Movie ]   [ Movie ]   [ Movie ]                │
│                                                                            │
├────────────────────────────────────────────────────────────────────────────┤
│  GÓC ĐIỆN ẢNH   Tất cả / Blog / Bình luận / Tin              Xem tất cả → │
│                                                                            │
│  [ Bài viết ]      [ Bài viết ]      [ Bài viết ]                         │
│                                                                            │
├────────────────────────────────────────────────────────────────────────────┤
│  RẠP LAK                                                                   │
│                                                                            │
│  [ Cinema Card ]   [ Cinema Card ]   [ Cinema Card ]                       │
├────────────────────────────────────────────────────────────────────────────┤
│ Footer                                                                     │
└────────────────────────────────────────────────────────────────────────────┘
```

## 6.3. Mobile

```text
┌──────────────────────────────┐
│ LAK        Search   Ticket ☰ │
├──────────────────────────────┤
│ FEATURED                     │
│                              │
│ [Backdrop / Poster]          │
│                              │
│ MOVIE TITLE                  │
│ T16 · Action · 125 phút      │
│                              │
│ [Đặt vé]                     │
├──────────────────────────────┤
│ Đặt vé nhanh                 │
│                              │
│ [Chọn phim ▼]                │
│ [Chọn rạp ▼]                 │
│ [Chọn ngày ▼]                │
│ [Tìm suất chiếu]             │
├──────────────────────────────┤
│ Phim               Xem tất cả│
│ Đang chiếu / Sắp chiếu       │
│                              │
│ [Movie] [Movie]              │
│ [Movie] [Movie]              │
├──────────────────────────────┤
│ Góc điện ảnh       Xem tất cả│
│ Tất cả / Blog / Bình luận…   │
│ [Bài viết]                   │
├──────────────────────────────┤
│ Rạp LAK                      │
│ [Cinema Card]                │
│ [Cinema Card]                │
└──────────────────────────────┘
```

## 6.4. States

### Loading

- Hero skeleton.
- Quick booking shell giữ nguyên.
- Movie card skeleton.

### Empty featured movie

Bỏ hero, không render block rỗng.

### Movie API error

```text
Không thể tải danh sách phim.
[Thử lại]
```

---

# C18 — Góc điện ảnh

Header dùng chung → tiêu đề Góc điện ảnh → bộ lọc chuyên mục → lưới bài viết → phân trang → footer. Lưới thu về một cột trên mobile. Thẻ bài viết gồm ảnh bìa tùy chọn, chuyên mục, ngày, tiêu đề và tóm tắt. Chi tiết hiển thị liên kết về chuyên mục, tiêu đề, tóm tắt, ảnh bìa nếu có và nội dung một cột.

---

# 7. C02 — Movie List

## 7.1. Desktop

```text
┌────────────────────────────────────────────────────────────────────────────┐
│ Header                                                                     │
├────────────────────────────────────────────────────────────────────────────┤
│ PHIM                                                                       │
│                                                                            │
│ [Đang chiếu] [Sắp chiếu]                                                   │
│                                                                            │
│ [Tìm tên phim____________________] [Thể loại ▼] [Ngày ▼] [Độ tuổi ▼]      │
│                                                                            │
│  24 phim                                                                   │
│                                                                            │
│ [Movie] [Movie] [Movie] [Movie]                                            │
│ [Movie] [Movie] [Movie] [Movie]                                            │
│ [Movie] [Movie] [Movie] [Movie]                                            │
│                                                                            │
│                           [Pagination]                                      │
└────────────────────────────────────────────────────────────────────────────┘
```

## 7.2. Mobile

```text
┌──────────────────────────────┐
│ ← Phim                       │
├──────────────────────────────┤
│ [Đang chiếu] [Sắp chiếu]     │
│                              │
│ [Tìm tên phim_____________]  │
│ [Bộ lọc 3]                   │
│                              │
│ [Movie] [Movie]              │
│ [Movie] [Movie]              │
│ [Movie] [Movie]              │
└──────────────────────────────┘
```

Filter drawer:

```text
┌──────────────────────────────┐
│ Bộ lọc                  [X]  │
├──────────────────────────────┤
│ Thể loại                    │
│ [Action ▼]                  │
│                             │
│ Ngày                        │
│ [15/09/2026 ▼]              │
│                             │
│ Phân loại tuổi              │
│ [Tất cả ▼]                  │
│                             │
│ [Xóa bộ lọc] [Áp dụng]      │
└──────────────────────────────┘
```

## 7.3. Empty

```text
Không tìm thấy phim phù hợp.
Hãy thử thay đổi bộ lọc.

[Xóa bộ lọc]
```

---

# 8. C03 — Movie Detail

## 8.1. Desktop

```text
┌────────────────────────────────────────────────────────────────────────────┐
│ Header                                                                     │
├────────────────────────────────────────────────────────────────────────────┤
│ Trang chủ / Phim / Movie Title                                             │
│                                                                            │
│ ┌───────────────┐   MOVIE TITLE                                            │
│ │               │                                                         │
│ │               │   [T16] Action · Adventure · 125 phút                   │
│ │    POSTER     │   Khởi chiếu 18/09/2026                                 │
│ │               │                                                         │
│ │               │   Mô tả phim...                                         │
│ │               │                                                         │
│ └───────────────┘   Đạo diễn: ...                                         │
│                     Quốc gia: ...                                         │
│                     Diễn viên: ...                                         │
│                                                                            │
│                     [Chọn suất chiếu] [Xem trailer]                         │
├────────────────────────────────────────────────────────────────────────────┤
│ SUẤT CHIẾU                                                                 │
│                                                                            │
│ [Rạp: Tất cả rạp ▼] [Ngày xem: 15/09 ▼]                                   │
│                                                                            │
│ LAK Cinema A                                                               │
│ [10:30] [13:20] [16:10] [20:00]                                           │
│                                                                            │
│ LAK Cinema B                                                               │
│ [09:45] [12:15] [18:30]                                                    │
└────────────────────────────────────────────────────────────────────────────┘
```

## 8.2. Mobile

```text
┌──────────────────────────────┐
│ ← Movie Detail               │
├──────────────────────────────┤
│       [Poster]               │
│                              │
│ MOVIE TITLE                  │
│ [T16] Action · 125 phút      │
│ 18/09/2026                   │
│                              │
│ Mô tả phim...                │
│ [Xem thêm]                   │
│ Quốc gia / Đạo diễn / DV      │
│                              │
│ [Xem trailer]                │
├──────────────────────────────┤
│ Suất chiếu                   │
│ [Rạp ▼] [Ngày xem ▼]         │
│                              │
│ LAK Cinema A                 │
│ [10:30] [13:20] [16:10]     │
├──────────────────────────────┤
└──────────────────────────────┘
```

CTA `Chọn suất chiếu` trong phần thông tin cuộn đến khối lịch chiếu ngay bên dưới; suất mở bán dẫn thẳng sang chọn ghế.

---

# 9. C04 — Showtime Selection

## 9.1. Desktop

```text
┌────────────────────────────────────────────────────────────────────────────┐
│ Header                                                                     │
├────────────────────────────────────────────────────────────────────────────┤
│ ← Movie Title                                                              │
│                                                                            │
│ CHỌN SUẤT CHIẾU                                                            │
│                                                                            │
│ [15 Thứ 3] [16 Thứ 4] [17 Thứ 5] [18 Thứ 6] [19 Thứ 7]                  │
│                                                                            │
│ [Chi nhánh hiện tại ▼]                                                     │
│                                                                            │
│ ┌────────────────────────────────────────────────────────────────────────┐ │
│ │ LAK Cinema A                                           123 Address     │ │
│ │                                                                        │ │
│ │ 2D       [10:30] [13:20] [16:10] [20:00]                              │ │
│ │ IMAX     [12:00] [18:00]                                               │ │
│ └────────────────────────────────────────────────────────────────────────┘ │
│                                                                            │
│ ┌────────────────────────────────────────────────────────────────────────┐ │
│ │ LAK Cinema B                                                           │ │
│ │ 2D       [09:45] [12:15] [18:30]                                      │ │
│ └────────────────────────────────────────────────────────────────────────┘ │
└────────────────────────────────────────────────────────────────────────────┘
```

## 9.2. Mobile

```text
┌──────────────────────────────┐
│ ← Chọn suất                  │
├──────────────────────────────┤
│ Movie Title                  │
│ [15] [16] [17] [18] →       │
│                              │
│ [Chi nhánh ▼]                │
│                              │
│ LAK Cinema A                 │
│ 123 Address                  │
│                              │
│ 2D                           │
│ [10:30] [13:20] [16:10]     │
│ [20:00]                      │
│                              │
│ IMAX                         │
│ [12:00] [18:00]             │
├──────────────────────────────┤
│ LAK Cinema B                 │
│ ...                          │
└──────────────────────────────┘
```

## 9.3. Showtime Chip

```text
┌──────────┐
│ 20:30    │
│ từ 90k   │
└──────────┘
```

Closed:

```text
┌──────────┐
│ 20:30    │
│ Đã đóng  │
└──────────┘
```

---

# 10. C05 — Seat Selection

## 10.1. Mục tiêu

Màn hình phải ưu tiên:

1. seat availability;
2. selected seats;
3. hold countdown;
4. total;
5. CTA.

Không để poster hoặc decoration chiếm không gian đáng kể.

## 10.2. Desktop

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│ Header                                                                       │
├──────────────────────────────────────────────────────────────────────────────┤
│ ← Movie Title             LAK Cinema A · Room 2      20:30 · 18/09          │
│                                                              Giữ ghế 04:32 │
├───────────────────────────────────────────────────┬──────────────────────────┤
│                                                   │ TÓM TẮT ĐẶT VÉ           │
│                  MÀN HÌNH                         │                          │
│            ═══════════════════                    │ Movie Title              │
│                                                   │ Cinema A · Room 2        │
│                                                   │ 20:30 · 18/09            │
│         A   □ □ □ □   □ □ □ □                    │                          │
│         B   □ □ □ □   □ □ □ □                    │ Ghế                      │
│         C   □ □ ■ ■   □ □ □ □                    │ A5 · VIP       90.000 ₫ │
│         D   □ □ □ □   ▣ ▣ □ □                    │ A6 · VIP       90.000 ₫ │
│         E   ═══ ═══   ═══ ═══                    │                          │
│                                                   │ Tạm tính      180.000 ₫ │
│                                                   │ Tổng          180.000 ₫ │
│                                                   │                          │
│  □ Trống   ■ Đang chọn   ◷ Đang giữ              │ [Tiếp tục]               │
│  ▣ Đã bán  ╱ Bị khóa     ═ Ghế đôi               │                          │
│                                                   │                          │
└───────────────────────────────────────────────────┴──────────────────────────┘
```

### Layout ratio

Main seat area:

```text
~70%
```

Summary:

```text
~30%
```

Summary sticky trong viewport.

## 10.3. Mobile

```text
┌──────────────────────────────┐
│ ← Chọn ghế             04:32 │
│ Movie · 20:30                │
├──────────────────────────────┤
│                              │
│         MÀN HÌNH             │
│      ═════════════           │
│                              │
│    ← pan / pinch zoom →      │
│                              │
│ A   □ □ □ □   □ □ □ □       │
│ B   □ □ ■ ■   □ □ □ □       │
│ C   □ □ □ □   ▣ ▣ □ □       │
│ D   ═══ ═══   ═══ ═══       │
│                              │
│ [−]                   [+]    │
├──────────────────────────────┤
│ □ Trống  ■ Chọn  ◷ Giữ      │
├──────────────────────────────┤
│ A5, A6        180.000 ₫      │
│ [Tiếp tục]                   │
└──────────────────────────────┘
```

Bottom area sticky.

Tap summary có thể mở bottom sheet:

```text
┌──────────────────────────────┐
│ Tóm tắt đặt vé          [X]  │
├──────────────────────────────┤
│ Movie Title                  │
│ Cinema A · Room 2            │
│ 20:30 · 18/09                │
│                              │
│ A5 VIP            90.000 ₫   │
│ A6 VIP            90.000 ₫   │
│                              │
│ Tổng             180.000 ₫   │
│                              │
│ [Tiếp tục]                   │
└──────────────────────────────┘
```

## 10.4. Loading

```text
Header metadata loaded

            MÀN HÌNH
        ═══════════════

        [seat skeleton]
        [seat skeleton]
        [seat skeleton]

Summary skeleton
```

Không render seat giả có thể click.

## 10.5. Conflict `409`

Inline state:

```text
┌─────────────────────────────────────────┐
│ ⚠ Ghế A5 vừa được người khác giữ.      │
│ Sơ đồ ghế đã được cập nhật.             │
└─────────────────────────────────────────┘
```

Ghế conflict highlight tạm thời rồi render state authoritative mới.

## 10.6. Hold Expired `410`

Modal:

```text
┌──────────────────────────────────────┐
│ Thời gian giữ ghế đã hết            │
│                                      │
│ Ghế của bạn đã được giải phóng.      │
│ Vui lòng chọn lại ghế.               │
│                                      │
│                         [Chọn lại]   │
└──────────────────────────────────────┘
```

Không giữ selected UI cũ sau khi backend trả trạng thái mới.

## 10.7. WebSocket disconnected

Banner nhỏ, không blocking:

```text
⚠ Kết nối realtime bị gián đoạn. Trạng thái ghế đang được đồng bộ lại.
```

---

# 11. C06 — Checkout

Contract cập nhật 2026-10-13: input voucher trong minh họa dưới đây chuyển vào C05 trước tạo booking; C06 hiển thị mã/giảm giá snapshot chỉ đọc. Áp dụng/xóa mã ở C05 gọi preview server, không giữ quota, không reset countdown. Sau timeout checkout giữ key/payload để retry. Tham khảo flow tại UI/UX C05–C06.

## 11.1. Desktop

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│ Header                                                                       │
├──────────────────────────────────────────────────────────────────────────────┤
│ ← Chọn ghế                    CHECKOUT                      Giữ ghế 03:41    │
├───────────────────────────────────────────┬──────────────────────────────────┤
│ THÔNG TIN KHÁCH HÀNG                     │ TÓM TẮT ĐƠN HÀNG                 │
│                                           │                                  │
│ Họ tên                                    │ Movie Title                      │
│ [Nguyễn Văn A_________________________]   │ Cinema A · Room 2                │
│                                           │ 20:30 · 18/09                    │
│ Email                                     │                                  │
│ [adam@example.com_____________________]   │ Ghế                              │
│                                           │ A5 VIP              90.000 ₫    │
│ VOUCHER                                   │ A6 VIP              90.000 ₫    │
│ [Nhập mã________________] [Áp dụng]       │                                  │
│                                           │ Tạm tính           180.000 ₫    │
│ PHƯƠNG THỨC THANH TOÁN                    │ Giảm giá                  0 ₫    │
│                                           │ Phí dịch vụ               0 ₫    │
│ (•) VNPay                                 │ ───────────────────────────────  │
│ ( ) MoMo                                  │ Tổng               180.000 ₫    │
│                                           │                                  │
│                                           │ [Thanh toán 180.000 ₫]           │
└───────────────────────────────────────────┴──────────────────────────────────┘
```

## 11.2. Mobile

```text
┌──────────────────────────────┐
│ ← Checkout             03:41 │
├──────────────────────────────┤
│ Thông tin đơn                │
│ Movie Title                  │
│ Cinema A · Room 2            │
│ 20:30 · 18/09                │
│ A5, A6                       │
│                              │
│ [Xem chi tiết giá]           │
├──────────────────────────────┤
│ Thông tin khách hàng         │
│ [Họ tên___________________]  │
│ [Email____________________]  │
├──────────────────────────────┤
│ Voucher                      │
│ [Mã___________] [Áp dụng]    │
├──────────────────────────────┤
│ Thanh toán                   │
│ (•) VNPay                    │
│ ( ) MoMo                     │
├──────────────────────────────┤
│ Tổng             180.000 ₫   │
│ [Thanh toán 180.000 ₫]       │
└──────────────────────────────┘
```

Bottom total/action sticky nếu nội dung dài.

## 11.3. Submit Loading

```text
[Đang tạo giao dịch...]
```

Button:

- disabled;
- giữ width;
- không cho double click.

## 11.4. Voucher invalid

Field-level:

```text
[SUMMER2026_____________] [Áp dụng]
Mã giảm giá không hợp lệ hoặc đã hết hạn.
```

Không chỉ toast.

---

# 12. C07 — Payment Result

## 12.1. VERIFYING

Desktop / mobile đều dùng centered status card.

```text
┌──────────────────────────────────────┐
│                ◌                     │
│                                      │
│      Đang xác nhận thanh toán        │
│                                      │
│ Giao dịch đang được xác nhận.        │
│ Vui lòng không thanh toán lại.       │
│                                      │
│ Booking: LAK-AB12CD                  │
└──────────────────────────────────────┘
```

Không có CTA `Thanh toán lại`.

## 12.2. SUCCESS

```text
┌──────────────────────────────────────┐
│                ✓                     │
│                                      │
│       Thanh toán thành công          │
│                                      │
│ Booking LAK-AB12CD                   │
│ Movie Title                          │
│ 20:30 · 18/09                        │
│ A5, A6                               │
│                                      │
│ [Xem vé]                             │
│ [Về trang chủ]                       │
└──────────────────────────────────────┘
```

## 12.3. FAILED

```text
┌──────────────────────────────────────┐
│                !                     │
│                                      │
│     Thanh toán chưa thành công       │
│                                      │
│ Giao dịch không được hoàn tất.       │
│                                      │
│ [Thử lại]                            │
│ [Xem booking]                        │
└──────────────────────────────────────┘
```

`Thử lại` chỉ xuất hiện khi backend xác nhận safe.

## 12.4. PAYMENT_REVIEW

```text
┌──────────────────────────────────────┐
│                ◷                     │
│                                      │
│      Đang xác nhận giao dịch         │
│                                      │
│ Chúng tôi đang đối soát giao dịch.   │
│ Không cần thanh toán lại.            │
│                                      │
│ [Xem booking]                        │
└──────────────────────────────────────┘
```

## 12.5. REFUND_PENDING

```text
┌──────────────────────────────────────┐
│                ↺                     │
│                                      │
│        Đang xử lý hoàn tiền          │
│                                      │
│ Thanh toán được ghi nhận sau hạn.    │
│ Vé sẽ không được phát hành.          │
│                                      │
│ [Theo dõi trạng thái]                │
└──────────────────────────────────────┘
```

## 12.6. EXPIRED

```text
┌──────────────────────────────────────┐
│                ⏱                     │
│                                      │
│       Phiên đặt vé đã hết hạn        │
│                                      │
│ Ghế đã được giải phóng.              │
│                                      │
│ [Chọn suất khác]                     │
└──────────────────────────────────────┘
```

---

# 13. C08 — My Tickets

## 13.1. Desktop

```text
┌────────────────────────────────────────────────────────────────────────────┐
│ Header                                                                     │
├────────────────────────────────────────────────────────────────────────────┤
│ VÉ CỦA TÔI                                                                 │
│                                                                            │
│ [Sắp xem] [Đã xem] [Đã hủy / hoàn]                                        │
│                                                                            │
│ ┌────────────────────────────────────────────────────────────────────────┐ │
│ │ Poster │ Movie Title                                                   │ │
│ │        │ 20:30 · 18/09/2026                                           │ │
│ │        │ LAK Cinema A · Room 2                                        │ │
│ │        │ Ghế A5, A6                                   [VALID]         │ │
│ │        │ Booking LAK-AB12CD                                            │ │
│ │        │                                  [Xem vé] [Yêu cầu hoàn]      │ │
│ └────────────────────────────────────────────────────────────────────────┘ │
│                                                                            │
│ [Ticket Card]                                                              │
└────────────────────────────────────────────────────────────────────────────┘
```

## 13.2. Mobile

```text
┌──────────────────────────────┐
│ ← Vé của tôi                 │
├──────────────────────────────┤
│ [Sắp xem] [Đã xem] [Đã hủy] │
├──────────────────────────────┤
│ [Poster] Movie Title         │
│          20:30 · 18/09       │
│          Cinema A · Room 2   │
│          A5, A6              │
│          [VALID]             │
│                              │
│ [Xem vé]                     │
│ [Yêu cầu hoàn]               │
├──────────────────────────────┤
│ ...                          │
└──────────────────────────────┘
```

## 13.3. Empty

```text
Bạn chưa có vé sắp xem.

[Khám phá phim]
```

---

# 14. C09 — Booking Detail

## Desktop

```text
┌────────────────────────────────────────────────────────────────────────────┐
│ ← Booking LAK-AB12CD                                      [PAID]          │
├───────────────────────────────────────────┬────────────────────────────────┤
│ THÔNG TIN SUẤT CHIẾU                     │ THANH TOÁN                      │
│ Movie Title                               │ VNPay                           │
│ Cinema A · Room 2                         │ 180.000 ₫                       │
│ 20:30 · 18/09                             │ Thành công                      │
│                                           │                                 │
│ GHẾ                                       │ VÉ                              │
│ A5 VIP                                    │ [VALID]                         │
│ A6 VIP                                    │ [Xem QR]                        │
│                                           │                                 │
│ GIÁ                                       │ HOÀN TIỀN                       │
│ Tạm tính ...                              │ Đủ điều kiện / Không đủ         │
│ Tổng ...                                  │ [Yêu cầu hoàn]                  │
└───────────────────────────────────────────┴────────────────────────────────┘
```

Mobile chuyển thành stack sections.

---

# 15. C10 — Refund Request

## 15.1. Step 1 — Eligibility

```text
┌──────────────────────────────────────┐
│ Yêu cầu hoàn vé                     │
│                                      │
│ Booking LAK-AB12CD                  │
│ Movie Title                         │
│ 20:30 · 18/09                       │
│                                      │
│ ✓ Còn trên 45 phút                  │
│ ✓ Vé chưa sử dụng                   │
│ ✓ Booking chưa hoàn                 │
│                                      │
│ [Tiếp tục]                          │
└──────────────────────────────────────┘
```

## 15.2. Step 2 — Reason & Preview

```text
┌──────────────────────────────────────┐
│ Lý do                               │
│ [Chọn lý do ▼]                      │
│                                      │
│ Số tiền dự kiến hoàn                │
│ 180.000 ₫                           │
│                                      │
│ Voucher                             │
│ Sẽ được khôi phục                   │
│                                      │
│ [Quay lại] [Tiếp tục]               │
└──────────────────────────────────────┘
```

## 15.3. Confirmation

```text
┌──────────────────────────────────────┐
│ Xác nhận yêu cầu hoàn               │
│                                      │
│ Booking sẽ được hủy và vé không     │
│ còn hiệu lực sau khi yêu cầu được   │
│ xử lý theo trạng thái nghiệp vụ.    │
│                                      │
│ Hoàn dự kiến: 180.000 ₫             │
│                                      │
│ [Không] [Xác nhận hoàn]             │
└──────────────────────────────────────┘
```

## 15.4. Processing

```text
Đã tiếp nhận
      ↓
Đang xử lý
      ↓
Đã hoàn / Hoàn thất bại
```

---

# 16. C11 — Login

## Desktop

```text
┌──────────────────────────────────────────────────────────────┐
│ LAK                                                          │
├──────────────────────────────────────────────────────────────┤
│                                                              │
│                    ĐĂNG NHẬP                                 │
│                                                              │
│                    Email                                     │
│                    [______________________]                  │
│                                                              │
│                    Mật khẩu                                  │
│                    [______________________]                  │
│                                                              │
│                    [Đăng nhập]                               │
│                                                              │
│                    Quên mật khẩu?                            │
│                    Chưa có tài khoản? Đăng ký                │
│                                                              │
└──────────────────────────────────────────────────────────────┘
```

Mobile giữ card full-width với padding 16px.

---

# 17. C12 — Register

```text
┌──────────────────────────────────────┐
│ Đăng ký tài khoản                   │
│                                      │
│ Họ tên                              │
│ [_______________________________]   │
│                                      │
│ Email                               │
│ [_______________________________]   │
│                                      │
│ Mật khẩu                            │
│ [_______________________________]   │
│                                      │
│ Xác nhận mật khẩu                   │
│ [_______________________________]   │
│                                      │
│ [Đăng ký]                           │
│                                      │
│ Đã có tài khoản? Đăng nhập          │
└──────────────────────────────────────┘
```

---

# 18. C13 — Forgot Password

```text
┌──────────────────────────────────────┐
│ Quên mật khẩu                       │
│                                      │
│ Nhập email của bạn. Nếu tài khoản   │
│ tồn tại, hệ thống sẽ gửi hướng dẫn. │
│                                      │
│ [Email___________________________]  │
│                                      │
│ [Gửi hướng dẫn]                     │
└──────────────────────────────────────┘
```

Response không tiết lộ email tồn tại hay không.

---

# 19. C14 — Reset Password

```text
┌──────────────────────────────────────┐
│ Đặt lại mật khẩu                    │
│                                      │
│ Mật khẩu mới                        │
│ [_______________________________]   │
│                                      │
│ Xác nhận mật khẩu                   │
│ [_______________________________]   │
│                                      │
│ [Cập nhật mật khẩu]                 │
└──────────────────────────────────────┘
```

Invalid/expired token có dedicated error state.

---

# 20. C15 — Profile

Hồ sơ có họ tên, email chỉ đọc, số điện thoại và ngày sinh tùy chọn. Liên kết riêng tới `/me/billing` để lưu thông tin người nhận hóa đơn mặc định; đổi mật khẩu theo luồng xác thực riêng. Checkout cho phép ghi nhận yêu cầu hóa đơn theo từng booking trước hạn thanh toán. Cảnh báo phân loại tuổi trên trang phim và checkout chỉ mang tính hướng dẫn, không khóa CTA.

```text
┌──────────────────────────────────────────────────────────────┐
│ Hồ sơ                                                       │
├──────────────────────────────────────────────────────────────┤
│ Họ tên                                                      │
│ [Nguyễn Văn A____________________________]                  │
│                                                             │
│ Email                                                       │
│ adam@example.com                                            │
│                                                             │
│ Số điện thoại                                              │
│ [09xxxxxxxx____________________________]                    │
│                                                             │
│ Ngày sinh (tùy chọn)                                       │
│ [dd/mm/yyyy___________________________]                     │
│ Dùng để cảnh báo phân loại phim.                            │
│                                                             │
│ [Lưu thay đổi]                                              │
├──────────────────────────────────────────────────────────────┤
│ [Thông tin hóa đơn]        [Đặt lại mật khẩu]               │
└──────────────────────────────────────────────────────────────┘
```

---

# 20.1. C16 — User Dashboard

## Desktop

```text
┌────────────────────────────────────────────────────────────────────────────┐
│ Header                                            Vé của tôi  Tài khoản ▼ │
├────────────────────────────────────────────────────────────────────────────┤
│ Xin chào, Nguyễn Văn A                                                   │
│ Tổng quan các vé và giao dịch của bạn                                     │
│                                                                            │
│ ┌────────────────────────────────────────────────────────────────────────┐ │
│ │ CÓ VẤN ĐỀ: Suất chiếu LAK-CD34 đã hủy                   [Xem booking] │ │
│ │ CẦN BẠN XỬ LÝ: LAK-AB12 còn hạn thanh toán             [Tiếp tục]    │ │
│ │ ĐANG ĐƯỢC XỬ LÝ: LAK-EF56 đang hoàn tiền               [Theo dõi]    │ │
│ └────────────────────────────────────────────────────────────────────────┘ │
│                                                                            │
│ ┌───────────────────────────────────────────┬────────────────────────────┐ │
│ │ VÉ SẮP XEM                               │ THAO TÁC NHANH             │ │
│ │ [Poster] Movie Title                     │ [Vé của tôi]               │ │
│ │ 20:30 · 18/09 · LAK Cinema A             │ [Lịch sử đặt vé]           │ │
│ │ Ghế A5, A6                    [Xem vé]   │ [Đặt vé mới] [Hồ sơ]        │ │
│ └───────────────────────────────────────────┴────────────────────────────┘ │
│                                                                            │
│ ĐẶT VÉ GẦN ĐÂY                                      [Xem tất cả]          │
│ [LAK-AB12 · Movie · 18/09 · Đã thanh toán] [Xem booking]                  │
│ [LAK-CD34 · Movie · 11/09 · Suất chiếu đã hủy] [Xem booking]              │
└────────────────────────────────────────────────────────────────────────────┘
```

Nhóm trạng thái rỗng được ẩn. `Có vấn đề` đứng đầu, đặc biệt khi suất chiếu bị hủy. Vé sắp xem chỉ hiển thị ticket `VALID` của booking `PAID`, showtime `SCHEDULED` và `startAt` gần nhất trong tương lai.

## Mobile

```text
┌──────────────────────────────┐
│ LAK                Account ▼ │
├──────────────────────────────┤
│ Xin chào, Nguyễn Văn A       │
│                              │
│ CÓ VẤN ĐỀ                    │
│ [Suất chiếu đã hủy] [Theo dõi]│
│ CẦN BẠN XỬ LÝ               │
│ [Chờ thanh toán] [Tiếp tục] │
│ ĐANG ĐƯỢC XỬ LÝ             │
│ [Đang hoàn tiền] [Theo dõi] │
│                              │
│ VÉ SẮP XEM                   │
│ [Poster] Movie Title         │
│          20:30 · 18/09       │
│          [Xem vé]            │
│                              │
│ THAO TÁC NHANH               │
│ [Vé] [Lịch sử]              │
│ [Đặt vé mới] [Hồ sơ]        │
│                              │
│ ĐẶT VÉ GẦN ĐÂY               │
│ [Booking card]               │
│                              │
└──────────────────────────────┘
```

Mobile giữ thứ tự: có vấn đề → cần bạn xử lý → đang được xử lý → vé sắp xem → bốn thao tác nhanh → booking gần đây. Discovery nằm ở Home, không tải carousel phim trong Dashboard.

## Loading / empty / error

- Skeleton cho dữ liệu tài khoản; lỗi booking không che navigation account.
- Không có vé sắp xem hiển thị `[Khám phá phim]`.
- Không có booking hiển thị `[Bạn chưa có booking nào]` và không render danh sách rỗng giả.

---

# 20.2. C17 — Booking History

## Desktop

```text
┌────────────────────────────────────────────────────────────────────────────┐
│ LỊCH SỬ ĐẶT VÉ                                                             │
│                                                                            │
│ [Tất cả] [Có vấn đề] [Cần bạn xử lý] [Đang được xử lý] [Hoàn tất / đã đóng]│
│ [Từ ngày] [Đến ngày] [Booking code________________] [Xóa bộ lọc]           │
│                                                                            │
│ ┌────────────────────────────────────────────────────────────────────────┐ │
│ │ LAK-AB12   Movie Title                              [Đã thanh toán]    │ │
│ │ 20:30 · 18/09/2026 · LAK Cinema A · Room 2                            │ │
│ │ Ghế A5, A6 · Đặt lúc 10:15 10/09/2026              [Xem vé]           │ │
│ └────────────────────────────────────────────────────────────────────────┘ │
│ ┌────────────────────────────────────────────────────────────────────────┐ │
│ │ LAK-CD34   Movie Title                    [Đang hoàn tiền]             │ │
│ │ ...                                                  [Xem vé]           │ │
│ └────────────────────────────────────────────────────────────────────────┘ │
│ Danh sách owner hiện tại; chưa hiển thị phân trang giả                    │
└────────────────────────────────────────────────────────────────────────────┘
```

## Mobile

```text
┌──────────────────────────────┐
│ ← Lịch sử đặt vé             │
├──────────────────────────────┤
│ [Trạng thái ▼] [Bộ lọc]      │
│ [Booking code____________]   │
├──────────────────────────────┤
│ LAK-AB12  [Đã thanh toán]    │
│ Movie Title                  │
│ 20:30 · 18/09                │
│ Cinema A · A5, A6            │
│ [Xem vé]                     │
├──────────────────────────────┤
│ ...                          │
└──────────────────────────────┘
```

Trên mobile bộ lọc xếp dọc trong form, không dùng drawer. Badge luôn đi kèm text; không ẩn trạng thái để tiết kiệm chiều ngang.

## State contract

- Danh sách dùng endpoint owner-only và không chứa QR payload.
- Card chỉ có CTA `Xem vé` khi đã phát hành ticket hoặc `Tiếp tục thanh toán` khi backend cho phép. Các trạng thái còn lại chỉ hiển thị thông tin tóm tắt; chưa có route Booking Detail riêng.
- Empty toàn bộ: `Bạn chưa có booking nào` + `[Khám phá phim]`.
- Empty theo filter: `Không có booking khớp bộ lọc` + `[Xóa bộ lọc]`.
- Lỗi giữ nguyên filter và hiển thị `[Thử lại]`; retry không tạo booking/payment mới.

---

# 21. S01 — QR Scanner

## Mobile

```text
┌──────────────────────────────┐
│ LAK Staff       Cinema A     │
├──────────────────────────────┤
│                              │
│ ┌──────────────────────────┐ │
│ │                          │ │
│ │          CAMERA          │ │
│ │                          │ │
│ │       ┌──────────┐       │ │
│ │       │ scan box │       │ │
│ │       └──────────┘       │ │
│ │                          │ │
│ └──────────────────────────┘ │
│                              │
│ [Bật đèn]                    │
│ [Nhập mã thủ công]           │
├──────────────────────────────┤
│ Scanner | Lookup | History   │
└──────────────────────────────┘
```

## Result — Valid

```text
┌──────────────────────────────┐
│ ✓ VÉ HỢP LỆ                 │
│                              │
│ Movie Title                  │
│ 20:30 · Room 2              │
│ Ghế A5, A6                  │
│                              │
│ [Quét vé tiếp theo]          │
└──────────────────────────────┘
```

## Result — Used

```text
┌──────────────────────────────┐
│ ⚠ VÉ ĐÃ ĐƯỢC SỬ DỤNG       │
│                              │
│ Quét lần đầu: 19:54         │
│ Scanner: Staff A            │
│                              │
│ [Quét vé tiếp theo]          │
└──────────────────────────────┘
```

## Result — Wrong Cinema

```text
┌──────────────────────────────┐
│ ✕ SAI CHI NHÁNH             │
│                              │
│ Vé thuộc LAK Cinema B       │
│                              │
│ [Quét vé tiếp theo]          │
└──────────────────────────────┘
```

---

# 22. S02 — Manual Ticket Lookup

```text
┌──────────────────────────────┐
│ Nhập mã vé                   │
├──────────────────────────────┤
│ [Ticket / Booking code____]  │
│ [Tra cứu]                    │
├──────────────────────────────┤
│ Movie Title                  │
│ 20:30 · Room 2              │
│ A5, A6                      │
│ [VALID]                      │
│                              │
│ [Xác thực vé]                │
└──────────────────────────────┘
```

---

# 23. S03 — Scan History

```text
┌──────────────────────────────┐
│ Lịch sử quét                 │
├──────────────────────────────┤
│ [Hôm nay ▼] [Kết quả ▼]      │
├──────────────────────────────┤
│ 19:54  LAK-X1  VALID         │
│ 19:52  LAK-X2  USED          │
│ 19:47  LAK-X3  WRONG CINEMA  │
│ ...                          │
└──────────────────────────────┘
```

---

# 24. A01 — Admin Dashboard

## Desktop

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Dashboard                         Cập nhật lúc 10:30    │
│                  │ [Hôm nay ▼] [01/09 — 16/09] [Tất cả chi nhánh ▼]       │
│ Dashboard        │                                                         │
│ Phim             │ [Doanh thu +Δ] [Booking +Δ] [Ghế bán +Δ] [Lấp đầy]   │
│ Rạp & phòng      │                                                         │
│ Suất chiếu       │ CẢNH BÁO VẬN HÀNH · HIỆN TẠI                         │
│ Bảng giá         │ [Review] [Quá hạn] [Refund lỗi] [Suất hủy]          │
│ Booking          │ [Đã trả tiền nhưng thiếu vé]                         │
│ Thanh toán       │                                                         │
│ Hoàn tiền        │ ┌────────────────────────────────────────────────────┐ │
│ Voucher          │ │ DOANH THU RÒNG THEO NGÀY                         │ │
│                  │ │                         Revenue                    │ │
│                  │ └────────────────────────────────────────────────────┘ │
│ Người dùng       │                                                         │
│ Báo cáo          │ ┌────────────────────────┐                             │
│                  │ │ Top Movies             │                             │
│                  │ │ Revenue · Ghế bán      │                             │
│                  │ └────────────────────────┘                             │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

## Filter and scope behavior

- Date preset: `Hôm nay`, `7 ngày`, `30 ngày`, `Tháng này`, `Tùy chọn`; ngày theo `Asia/Ho_Chi_Minh`, inclusive, tối đa 366 ngày.
- `SUPER_ADMIN` thấy `Tất cả chi nhánh`; `CINEMA_MANAGER` chỉ thấy chi nhánh được gán. Một manager có đúng một chi nhánh thì filter bị khóa và vẫn hiển thị tên scope.
- Filter ngày áp dụng cho KPI theo kỳ, chart và Top Movies. Operational Alerts chỉ theo cinema scope và có nhãn `Hiện tại`.
- Đổi filter giữ số liệu cũ ở trạng thái `Đang cập nhật`; response cũ đến muộn không được ghi đè filter mới.

## Metric presentation

- `Doanh thu ròng`: payment thành công trong kỳ trừ refund đã hoàn tất trong kỳ.
- `Booking thành công`: số booking duy nhất có payment `SUCCESS` theo `paidAt`; retry/payment trùng không làm tăng số liệu.
- `Ghế đã bán`: số `booking_items` của payment `SUCCESS` theo `paid_at`, là ghế bán gộp chứ không phải ticket entity.
- `Lấp đầy`: ghế `SOLD` / ghế không `BLOCKED` của suất `SCHEDULED` bắt đầu trong kỳ; mẫu số 0 hiển thị `0%`.
- `Operational Alerts`: chỉ ngoại lệ; `PENDING_PAYMENT` còn hạn không tính. Tổng đếm booking duy nhất, các nhóm có thể chồng nhau.

KPI card chỉ hiển thị metric có ý nghĩa. Frontend không cộng dữ liệu từ bảng phân trang để tạo KPI hoặc top lists; widget chưa có read model backend phải hiển thị empty state, không mock.

## Mobile / tablet

```text
┌──────────────────────────────┐
│ Dashboard                    │
│ [Thời gian ▼] [Chi nhánh ▼]  │
├──────────────────────────────┤
│ [Doanh thu] [Booking thành công]│
│ [Ghế đã bán] [Lấp đầy]      │
│                              │
│ OPERATIONAL ALERTS · HIỆN TẠI│
│ [Payment review] [Refund lỗi]│
│ [Quá hạn] [Suất hủy]        │
│                              │
│ REVENUE CHART (scroll/fit)   │
│                              │
│ Top Movies                   │
└──────────────────────────────┘
```

Tablet/mobile xếp chart và top lists một cột. KPI quan trọng không bị ẩn; filter có thể vào drawer nhưng scope hiện tại luôn nhìn thấy.

## Loading / empty / error / reconciliation

- Skeleton giữ kích thước card và chart; từng widget retry độc lập.
- Không có giao dịch: hiển thị số 0 và chart empty state, không bỏ toàn bộ Dashboard.
- Hiển thị `Cập nhật lúc HH:mm`; Dashboard không tự nhận là realtime.
- Tổng các điểm revenue theo ngày phải bằng KPI doanh thu ròng trong cùng filter. Nếu backend báo dữ liệu chưa đồng bộ, hiển thị cảnh báo và CTA `Thử lại`/`Xem báo cáo`.

---

# 25. A02 — Movie Management


```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Phim                                  [+ Thêm phim]    │
│                  │                                                         │
│                  │ [Tìm phim________________] [Trạng thái ▼] [Thể loại ▼]│
│                  │                                                         │
│                  │ ┌────────────────────────────────────────────────────┐ │
│                  │ │ Poster | Tên phim | Ngày | Rating | Status | ... │ │
│                  │ ├────────────────────────────────────────────────────┤ │
│                  │ │ ...                                               │ │
│                  │ │ ...                                               │ │
│                  │ └────────────────────────────────────────────────────┘ │
│                  │                                            Pagination  │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

Create/edit dùng page hoặc large modal/drawer tùy complexity; không dùng modal nhỏ cho form dài.

---

# A02b — Banner Management

`/admin/banners` (Super Admin). Header + nút thêm; danh sách hàng gồm thumbnail, phim hoặc mô tả quảng cáo, loại, trạng thái, lịch, lên/xuống, sửa, lưu trữ. Dialog thêm/sửa cho phép chọn “Không gắn phim” với banner ảnh; khi đó cần mô tả ảnh và hero chỉ hiện ảnh, không có link. Video vẫn bắt buộc chọn phim. Form còn có tải ảnh, preview, loại, trạng thái, thứ tự, bắt đầu/kết thúc và nút lưu. Có trạng thái loading, empty và lỗi.

---

# A02c — Quản lý Góc điện ảnh

`/admin/articles` (Super Admin). Header với nút Viết bài → danh sách gồm tiêu đề, chuyên mục, trạng thái và thao tác → phân trang. Dialog tạo hoặc sửa gồm tiêu đề, chuyên mục, tóm tắt, nội dung, ảnh bìa tùy chọn và thao tác lưu hoặc xuất bản theo trạng thái.

---

# 26. A03 — Cinema Management

## Mở rộng chi nhánh — 2026-10-14

- Card có tỉnh/thành, trạng thái bằng chữ, số phòng và **Xem chi nhánh**. Phân trang 12 card; filter q/city/status/page trên URL. Mobile dùng drawer bộ lọc.
- `/admin/cinemas/:cinemaId`: tên/địa chỉ rạp, liên kết về danh sách; ba mục **Tổng quan · Phòng & ghế · Nhân viên**, lưu query `tab`.
- Tổng quan: bốn card số phòng/ghế/nhân viên đang làm/đã nghỉ; thông tin rạp và manager. Một Cinema Manager chỉ quản lý chi nhánh đó; nhân viên không có tài khoản.
- Form tạo rạp của Super Admin gồm thông tin chi nhánh và manager. Rạp lưu trữ chưa có manager có nút cấp tài khoản; không kích hoạt trước khi có manager. Không có luồng tự đổi manager/gán tài khoản khách hàng.
- Nhân viên: tìm mã/họ tên, lọc vị trí/trạng thái, phân trang; form mã bất biến, họ tên, vị trí, ngày vào làm, trạng thái. Đổi trạng thái cần xác nhận. Lỗi phiên bản giữ bản nháp, khóa lưu và cho tải bản mới nhất tường minh.

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Rạp                                   [+ Thêm rạp]     │
│                  │                                                         │
│                  │ [Search_______________] [City ▼] [Status ▼]            │
│                  │                                                         │
│                  │ Cinema A                                                │
│                  │ 123 Address · Active                                    │
│                  │ 5 phòng                                                 │
│                  │ [Xem phòng] [Chỉnh sửa]                                 │
│                  │                                                         │
│                  │ Cinema B                                                │
│                  │ ...                                                     │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

---

# 27. A04 — Auditorium & Seat Layout

## Desktop

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Room 2 — Cinema A                         [Lưu]        │
│                  │                                                         │
│                  │ Tên phòng [Room 2__________] Format [2D ▼]             │
│                  │                                                         │
│                  │                MÀN HÌNH                                  │
│                  │            ═══════════════                              │
│                  │                                                         │
│                  │ A    □ □ □ □   □ □ □ □                                 │
│                  │ B    □ □ □ □   □ □ □ □                                 │
│                  │ C    □ □ □ □   □ □ □ □                                 │
│                  │ D    ═══ ═══   ═══ ═══                                 │
│                  │                                                         │
│                  │ [Thêm hàng] [Seat type ▼]                              │
│                  │                                                         │
│                  │ ⚠ Thay đổi layout có thể ảnh hưởng suất chiếu tương lai│
└──────────────────┴─────────────────────────────────────────────────────────┘
```

Existing showtime/booking safety do backend quyết định; UI phải render restriction.

Cinema Detail và route cũ `/admin/cinemas/:cinemaId/auditoriums` dùng chung editor. Danh sách phòng ở trái trên desktop, cuộn ngang trên mobile. Ghế xếp đúng hàng/số, giữ khoảng trống theo số ghế; sơ đồ cuộn độc lập. Chú giải có chữ/ký hiệu cho thường/VIP/đôi/khóa; ghế có accessible name đầy đủ.

Phòng có suất chiếu hiển thị chỉ xem, không có thao tác sửa/lưu. Phòng chưa có suất cho thêm hàng, khóa/mở khóa và bỏ ghế trong bản nháp; ghế đôi đi theo cặp. Đổi phòng hoặc đi theo liên kết khi có bản nháp phải xác nhận bỏ thay đổi; đóng/reload tab dùng xác nhận của browser. Lỗi lưu chưa xác định kết quả yêu cầu tải lại từ máy chủ trước khi sửa tiếp.

---

# 28. A05 — Showtime Management

Hai chế độ **Bảng chi tiết** và **Lịch theo phòng** (thẻ sắp theo giờ bắt đầu, không kéo thả); filter cinema/date/room/movie/view trên URL. Form tạo suất có nhãn giá ghi đè cả ba loại ghế và preview từ máy chủ; kết thúc gồm dọn phòng, giá đôi theo mỗi ghế. Preview mất hiệu lực khi sửa form, không giữ giá. Hủy suất dùng dialog xác nhận; khi server báo có ghế ảnh hưởng, giải thích lý do nút bị vô hiệu.

## Desktop

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Suất chiếu                         [+ Tạo suất chiếu]  │
│                  │                                                         │
│                  │ [Ngày ▼] [Rạp ▼] [Phòng ▼] [Phim ▼]                   │
│                  │                                                         │
│                  │ 08:00     10:00     12:00     14:00     16:00          │
│                  │ ───────────────────────────────────────────────────     │
│                  │ Room 1   [Movie A──────]    [Movie B────────]          │
│                  │ Room 2        [Movie C──────────]                      │
│                  │ Room 3   [Movie D────]          [Movie E────]          │
│                  │                                                         │
│                  │ [List view] [Calendar view]                             │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

## Create Showtime

```text
┌──────────────────────────────────────────────┐
│ Tạo suất chiếu                              │
│                                              │
│ Phim                                        │
│ [Movie ▼]                                   │
│                                              │
│ Rạp                                         │
│ [Cinema ▼]                                  │
│                                              │
│ Phòng                                       │
│ [Room ▼]                                    │
│                                              │
│ Bắt đầu                                     │
│ [18/09/2026] [20:30]                        │
│                                              │
│ Kết thúc dự kiến                            │
│ 22:45                                       │
│                                              │
│ Giá                                         │
│ [Price profile ▼]                           │
│                                              │
│ [Hủy] [Tạo suất chiếu]                      │
└──────────────────────────────────────────────┘
```

Conflict:

```text
Phòng 2 đã có suất 19:00–21:10.
Hãy chọn giờ hoặc phòng khác.
```

---

# 29. A06 — Pricing

Bảng giá phân biệt **Hệ thống · dùng chung** và **Chi nhánh**. Manager đọc bảng giá hệ thống, chỉ sửa bảng giá chi nhánh được cấp. Thêm/sửa dùng form đầy đủ; xóa quy tắc/ngừng hiệu lực có xác nhận. Preview chọn phim/phòng/ngày/giờ và ghi đè tùy chọn; kết quả có giá từng loại ghế, nguồn giá và mốc đóng bán/kết thúc do máy chủ tính.

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Bảng giá                           [+ Price profile]    │
│                  │                                                         │
│                  │ Profile: Default 2026                                  │
│                  │ Effective: 01/09 → 31/12                               │
│                  │                                                         │
│                  │ ┌────────────────────────────────────────────────────┐ │
│                  │ │ Rule | Day | Time | Format | Seat | Amount | Prio │ │
│                  │ ├────────────────────────────────────────────────────┤ │
│                  │ │ ...                                               │ │
│                  │ └────────────────────────────────────────────────────┘ │
│                  │                                                         │
│                  │ [Preview resulting price]                              │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

Override showtime phải có badge rõ:

```text
[OVERRIDE]
```

---

# 30. A07 — Booking Management

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Booking                                                 │
│                  │                                                         │
│                  │ [Booking / email / phone_____________]                 │
│                  │ [Status ▼] [Cinema ▼] [Date ▼]                         │
│                  │                                                         │
│                  │ ┌────────────────────────────────────────────────────┐ │
│                  │ │ Code | Customer | Showtime | Amount | Status | ...│ │
│                  │ ├────────────────────────────────────────────────────┤ │
│                  │ │ ...                                               │ │
│                  │ └────────────────────────────────────────────────────┘ │
│                  │                                            Pagination  │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

Booking detail dùng read-focused layout, không editable raw transaction data.

Mã đơn ở Booking, Payment và Refund mở drawer chỉ đọc: phim/rạp/khách hàng, giờ Việt Nam, ghế/giá snapshot, tạm tính/giảm giá/phí/tổng, lịch sử thanh toán/hoàn và trạng thái vé. Không hiện QR, token, signature hoặc payload nhà cung cấp. Mỗi lịch sử tối đa 100 bản ghi gần nhất, có thông báo khi còn thêm; các trang danh sách vẫn tra cứu đầy đủ bằng phân trang.

---

# 31. A08 — Payment Management

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Thanh toán                                              │
│                  │                                                         │
│                  │ [Search transaction________________] [Status ▼]         │
│                  │                                                         │
│                  │ ┌────────────────────────────────────────────────────┐ │
│                  │ │ Booking | Provider | Amount | Status | Paid at    │ │
│                  │ ├────────────────────────────────────────────────────┤ │
│                  │ │ ...                                               │ │
│                  │ └────────────────────────────────────────────────────┘ │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

Không hiển thị provider secret/raw signature.

---

# 32. A09 — Refund Management

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Hoàn tiền                                               │
│                  │                                                         │
│                  │ [Status ▼] [Cinema ▼] [Date ▼]                          │
│                  │                                                         │
│                  │ Refund LAK-R01                    [REQUESTED]           │
│                  │ Booking LAK-AB12CD                                      │
│                  │ 180.000 ₫                                               │
│                  │ Reason ...                                              │
│                  │                                      [Xem chi tiết]    │
│                  │                                                         │
│                  │ Refund LAK-R02                    [FAILED]              │
│                  │ ...                                                     │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

Manual action phải confirmation + audit expectation.

---

# 33. A10 — Voucher Management

SA-only: bảng như dưới, form drawer thêm phim/rạp/window/quota/version; field điều kiện đã dùng chỉ đọc. Status action cần confirmation; conflict version yêu cầu reload. Mobile filter drawer, table scroll và form một cột.

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Voucher                              [+ Tạo voucher]   │
│                  │                                                         │
│                  │ [Search_________] [Status ▼] [Date ▼]                  │
│                  │                                                         │
│                  │ CODE      DISCOUNT     USAGE      DATE         STATUS   │
│                  │ LAK20     20%          55/100     ...          ACTIVE   │
│                  │ ...                                                     │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

---

# 34. A11 — User Management

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Người dùng                                              │
│                  │                                                         │
│                  │ [Name / email________________] [Role ▼] [Status ▼]     │
│                  │                                                         │
│                  │ Name | Email | Role | Cinema scope | Status | Actions  │
│                  │ ...                                                     │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

Lock user:

```text
┌──────────────────────────────────────┐
│ Khóa tài khoản?                     │
│                                      │
│ Người dùng sẽ không thể đăng nhập.  │
│                                      │
│ [Hủy] [Khóa tài khoản]              │
└──────────────────────────────────────┘
```

---

# 35. A12 — Reports

Thêm groupBy DAY/MOVIE/CINEMA/SHOWTIME, pagination và nút CSV cạnh filter. Tab Voucher dùng cùng khung, không occupancy; KPI luôn totals toàn filter. Màn Audit `/admin/audit` tái dùng bảng/filter + detail drawer: Time | Actor ID | Action | Entity | Cinema | Request ID; chỉ metadata an toàn và CSV cùng scope.

```text
┌──────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar          │ Báo cáo                                                 │
│                  │                                                         │
│                  │ [Date range ▼] [Cinema ▼] [Movie ▼]                    │
│                  │                                                         │
│                  │ [Revenue] [Ghế đã bán] [Bookings] [Occupancy]          │
│                  │                                                         │
│                  │ ┌────────────────────────────────────────────────────┐ │
│                  │ │                    CHART                           │ │
│                  │ └────────────────────────────────────────────────────┘ │
│                  │                                                         │
│                  │ Breakdown table                                         │
└──────────────────┴─────────────────────────────────────────────────────────┘
```

Reports dùng cùng định nghĩa metric, timezone và cinema scope với Dashboard. Đây là màn breakdown chi tiết theo thời gian/phim/rạp; Dashboard chỉ cung cấp snapshot và drill-down.

Implementation 200.9/200.10: chart đặt giữa KPI và bảng, ghi rõ chỉ dùng dữ liệu trang hiện tại; tab Voucher thay chart/occupancy bằng nhãn payment và quota lifecycle. Bộ lọc mobile là drawer; table cuộn ngang. CSV cạnh filter xuất toàn filter đã áp dụng; có giới hạn 10.000 dòng, busy/cancel và lỗi/retry, cùng layout desktop/mobile. Khi refresh cùng filter, snapshot cũ giữ nguyên với trạng thái đang cập nhật/lỗi mạng; đổi filter dùng skeleton, sai quyền xóa snapshot cũ.

---

# 36. Shared Loading Patterns

## 36.1. Full-page loading

Không dùng spinner full-screen nếu có thể skeleton đúng layout.

Ví dụ list:

```text
[████████████] [████]
[████████████] [████]
[████████████] [████]
```

## 36.2. Inline refresh

Khi dữ liệu cũ vẫn usable:

```text
Đang cập nhật...
```

Không blank toàn bộ screen.

---

# 37. Shared Error Patterns

## 37.1. Recoverable error

```text
Không thể tải dữ liệu.
[Thử lại]
```

## 37.2. Forbidden

```text
Bạn không có quyền truy cập nội dung này.
[Quay lại]
```

## 37.3. Not found

```text
Không tìm thấy nội dung.
[Về trang chủ]
```

## 37.4. Rate limited

```text
Bạn đã thao tác quá nhiều lần.
Vui lòng thử lại sau.
```

Không hiển thị raw HTTP status trong primary copy.

---

# 38. Sticky Action Rules

Sticky bottom CTA được phép trên mobile khi:

- action là primary;
- screen dài;
- action phụ thuộc dữ liệu phía trên;
- giữ CTA visible cải thiện conversion/safety.

Ví dụ:

- Movie Detail → `Chọn suất chiếu`;
- Seat Selection → `Tiếp tục`;
- Checkout → `Thanh toán`;
- Refund confirmation → `Xác nhận`.

Sticky area phải tránh che content cuối screen.

---

# 39. Modal / Drawer Rules

## Modal

Dùng cho:

- destructive confirmation;
- short focused task;
- state requiring acknowledgement.

Không dùng modal cho form CRUD dài.

## Drawer

Dùng cho:

- mobile filters;
- booking summary mobile;
- compact contextual controls.

---

# 40. Data Table Rules

Desktop table:

```text
Title + Primary Action
Filters
Table
Pagination
```

Nếu có nhiều action:

```text
[⋮]
```

Không đặt:

```text
[View] [Edit] [Delete] [Refund] [More]
```

trên mọi row.

---

# 41. Mobile Table Rules

Ưu tiên theo thứ tự:

1. giữ table với horizontal scroll nếu relationship giữa cột quan trọng;
2. card list nếu mỗi record có hierarchy rõ;
3. không ẩn critical status.

---

# 42. Responsive Review Matrix

Mỗi screen phải review tối thiểu:

```text
375px
768px
1024px
1280px
```

Seat Selection và Scanner nên kiểm tra thêm thiết bị mobile thấp chiều cao.

---

# 43. Keyboard Flow

Các screen tương tác chính phải có tab order hợp lý.

Ví dụ Seat Selection:

```text
Header
→ seat map controls
→ selectable seats
→ booking summary
→ Continue
```

Không tạo focus trap ngoài modal/dialog.

---

# 44. Screen Reader Expectations

Seat:

```text
Ghế A5, loại VIP, còn trống
```

Showtime:

```text
Suất 20 giờ 30, phòng 2D, giá từ 90 nghìn đồng
```

Payment status:

```text
Thanh toán đang được xác nhận
```

Không chỉ đọc icon.

---

# 45. Agent Implementation Checklist

Trước khi coding một screen, agent phải xác nhận:

```text
[ ] Screen ID và route.
[ ] Role/Auth requirement.
[ ] Main CTA.
[ ] Desktop layout.
[ ] Mobile transformation.
[ ] Required components.
[ ] Loading state.
[ ] Empty state.
[ ] Error state.
[ ] Business-specific state.
[ ] Retry semantics.
[ ] Accessibility.
```

Sau khi code:

```text
[ ] Không thay đổi hierarchy chính.
[ ] Không thêm CTA cạnh tranh với CTA chính.
[ ] Không tự tạo business state.
[ ] Không tự tính authoritative price.
[ ] Không reset hold countdown.
[ ] Không coi payment redirect là success.
[ ] Không coi WebSocket là source of truth.
[ ] Mobile không phải desktop thu nhỏ.
[ ] Focus/keyboard hoạt động.
[ ] Critical status không chỉ dùng màu.
```

---

# 46. Stakeholder Review Checklist

Khi review wireframe, stakeholder không cần đánh giá màu sắc chi tiết.

Cần trả lời:

## Navigation

- Có tìm được chức năng cần thiết không?
- Luồng có tự nhiên không?

## Information hierarchy

- Thông tin quan trọng nhất có nổi bật không?
- Có thông tin dư không?

## Booking

- Có biết đang chọn phim/rạp/suất nào không?
- Ghế và tổng tiền có rõ không?
- Countdown có dễ thấy không?

## Payment

- Có biết trạng thái giao dịch hiện tại không?
- Có nguy cơ user thanh toán lại không?

## Ticket

- Có dễ tìm QR không?
- Có hiểu ticket status không?

## Admin

- Có tìm kiếm/lọc được dữ liệu vận hành nhanh không?
- Destructive action có đủ cảnh báo không?
- Có phân biệt KPI theo kỳ với backlog hiện tại không?
- Cinema filter có phản ánh đúng scope của role không?

## Customer account

- Dashboard có đưa việc cần xử lý và vé sắp xem lên trước nội dung khám phá không?
- Booking History có khác biệt rõ với My Tickets và giữ trạng thái giao dịch quan trọng trên mobile không?

---

# 47. Priority triển khai wireframe

## Phase 1 — Core Booking

Ưu tiên implement:

```text
C11 Login
C12 Register
C01 Home
C02 Movie List
C03 Movie Detail
C04 Showtime Selection
C05 Seat Selection
C06 Checkout
C07 Payment Result
C08 My Tickets
C16 User Dashboard
C17 Booking History
```

## Phase 2 — Operations

```text
S01 QR Scanner
A01 Dashboard
A02 Movie Management
A03 Cinema Management
A04 Auditorium & Seat Layout
A05 Showtime Management
A06 Pricing
A07 Booking Management
A08 Payment Management
A09 Refund Management
```

## Phase 3 — Supporting UX

```text
C09 Booking Detail
C10 Refund Request
C13 Forgot Password
C14 Reset Password
C15 Profile
S02 Manual Lookup
S03 Scan History
A10 Voucher
A11 Users
A12 Reports
```

Priority này không thay thế dependency trong `task.md`.

---

# 48. Definition of Done cho wireframe implementation

Một wireframe được xem là chuyển thành UI thành công khi:

```text
[ ] Hierarchy giữ đúng.
[ ] CTA chính giữ đúng.
[ ] Layout desktop tương ứng.
[ ] Mobile transformation tương ứng.
[ ] Component lấy từ design system.
[ ] Critical state visible.
[ ] Loading state implemented.
[ ] Empty state implemented nếu cần.
[ ] Error state implemented.
[ ] Conflict/expired/payment states implemented nếu liên quan.
[ ] Responsive không che nội dung.
[ ] Keyboard usable.
[ ] Screen reader semantics có đủ.
[ ] Không dùng màu làm tín hiệu duy nhất.
[ ] Backend vẫn là source of truth.
```

---

# 49. Phạm vi ngoài wireframe

File này không định nghĩa:

- API payload;
- database schema;
- backend transaction;
- payment signature;
- detailed Tailwind class;
- exact animation easing;
- exact icon SVG;
- pixel-perfect visual mockup.

Các nội dung trên phải thuộc tài liệu hoặc layer tương ứng.

---

# 50. Kết luận

Wireframe của LAK được thiết kế theo ba ưu tiên:

```text
1. User luôn biết mình đang ở đâu trong flow.
2. Critical business state luôn nhìn thấy.
3. Primary action luôn rõ nhưng không gây thao tác trùng.
```

Đối với customer flow, ba màn hình cần tuân thủ wireframe chặt nhất là:

```text
C05 Seat Selection
C06 Checkout
C07 Payment Result
```

Đây là ba điểm có rủi ro UX và business cao nhất.

Đối với operations, các màn hình cần ưu tiên tính rõ ràng hơn tính trang trí:

```text
S01 QR Scanner
A05 Showtime Management
A07 Booking Management
A09 Refund Management
```

Mọi implementation khác wireframe đáng kể phải được xem là một design decision mới và cần được review thay vì để coding agent tự quyết định.

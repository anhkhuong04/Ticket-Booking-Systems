# LAK — UI/UX Specification

> **Phiên bản:** 2.1<br>
> **Phạm vi:** Website khách hàng, trang quản trị và giao diện quét vé  
> **Phong cách:** Clean, professional, light cinema  
> **Mục tiêu sử dụng:** Source of truth cho thiết kế UI/UX, frontend implementation, coding agent và stakeholder review  
> **Nguồn:** `docs/overview.md`, `docs/BE/design-systems.md`, phiên bản UI/UX trước đó và các quyết định UX đã chốt trong quá trình thiết kế.

---

# 1. Mục đích tài liệu

Tài liệu này định nghĩa cách hệ thống LAK phải **trông như thế nào, hành xử như thế nào và phản hồi như thế nào** trên các màn hình chính.

Tài liệu trả lời bốn câu hỏi:

1. Hệ thống có những màn hình nào?
2. Mỗi màn hình được bố trí như thế nào?
3. Các component tương tác ra sao?
4. UI phải phản ứng thế nào trước loading, lỗi, conflict, timeout và thay đổi trạng thái nghiệp vụ?

Tài liệu này không thay thế system design hoặc API contract. Backend vẫn là nguồn quyết định đối với:

- trạng thái ghế;
- giá vé;
- booking;
- payment;
- refund;
- ticket;
- authorization.

Frontend chỉ trình bày và tương tác với các trạng thái do backend cung cấp.

---

# 2. UX Principles

## 2.1. Booking-first

Luồng chính phải giúp người dùng đi từ:

```text
Chọn phim
→ Chọn rạp / suất chiếu
→ Chọn ghế
→ Checkout
→ Thanh toán
→ Nhận vé
```

với số bước và lượng nhập liệu tối thiểu.

Không tạo các bước trung gian không mang giá trị nghiệp vụ.

---

## 2.2. State clarity

Các trạng thái quan trọng phải luôn dễ nhận biết:

- ghế còn trống;
- ghế đang giữ;
- ghế đã bán;
- booking chờ thanh toán;
- payment đang xác nhận;
- payment thành công;
- payment thất bại;
- refund đang xử lý;
- ticket hợp lệ hoặc đã sử dụng.

Không truyền đạt trạng thái chỉ bằng màu sắc.

---

## 2.3. Price transparency

Người dùng phải biết rõ:

- giá từng ghế;
- phụ thu;
- voucher;
- giảm giá;
- phí dịch vụ;
- tổng tiền.

Không xuất hiện chi phí bất ngờ ở bước cuối.

Giá authoritative luôn lấy từ backend.

---

## 2.4. Failure-safe UX

Retry, refresh hoặc mất kết nối không được làm:

- giữ ghế trùng;
- tạo booking trùng;
- tạo payment trùng;
- kéo dài hold trái quy tắc;
- khiến người dùng hiểu sai trạng thái thanh toán.

Khi trạng thái chưa chắc chắn, UI phải trình bày đúng sự không chắc chắn đó.

---

## 2.5. Responsive by design

Mobile không phải desktop thu nhỏ.

Các layout phức tạp phải có cách trình bày phù hợp mobile, ví dụ:

- filter → drawer;
- booking sidebar → bottom sheet;
- seat map → pan/zoom;
- CTA quan trọng → sticky bottom action.

---

## 2.6. Accessibility by default

Accessibility là Definition of Done, không phải phần polish cuối dự án.

Mọi màn hình P0 phải hỗ trợ:

- keyboard;
- focus visible;
- semantic HTML;
- screen reader;
- touch target phù hợp;
- contrast phù hợp;
- reduced motion.

---

# 3. Vai trò người dùng

LAK có bốn nhóm vai trò UI chính.

| Vai trò | Mục tiêu chính |
|---|---|
| Public visitor | Khám phá phim, rạp và suất chiếu |
| Customer | Đặt vé, thanh toán, xem vé, refund |
| Ticket Staff | Quét và xác thực vé |
| Cinema Manager / Super Admin | Quản lý vận hành và dữ liệu |

Frontend guard chỉ cải thiện UX. Authorization thật luôn được kiểm tra ở backend.

---

# 4. Information Architecture

## 4.1. Customer

```text
Home
├── Movies
│   ├── Now Showing
│   ├── Coming Soon
│   └── Movie Detail
│       └── Showtime Selection
│           └── Seat Selection
│               └── Checkout
│                   └── Payment Result
│
├── Cinemas
├── Góc điện ảnh
│   └── Blog điện ảnh
│
└── Account
    ├── Dashboard
    ├── My Tickets
    ├── Booking History
    │   └── Booking Detail
    │       └── Refund Request
    └── Profile
```

---

## 4.2. Staff

```text
Staff
├── QR Scanner
├── Manual Ticket Lookup
└── Scan History
```

---

## 4.3. Admin

```text
Dashboard
├── Catalog
│   ├── Movies
│   ├── Genres
│   ├── Home Banners (Super Admin)
│   └── Góc điện ảnh (Super Admin)
├── Cinema Operations
│   ├── Cinemas
│   ├── Auditoriums
│   ├── Seats
│   └── Showtimes
├── Commerce
│   ├── Pricing
│   ├── Bookings
│   ├── Payments
│   ├── Refunds
│   └── Vouchers
├── Users
└── Reporting
```

---

# 5. Screen Inventory

Routes dưới đây là contract frontend đề xuất cho implementation.

## 5.1. Customer screens

| ID | Screen | Route | Auth | Priority |
|---|---|---|---|---|
| C01 | Home | `/` | No | P0 |
| C02 | Movie List | `/movies` | No | P0 |
| C03 | Movie Detail | `/movies/:id` | No | P0 |
| C04 | Showtime Selection | `/movies/:id/showtimes` | No | P0 |
| C05 | Seat Selection | `/showtimes/:id/seats` | Yes | P0 |
| C06 | Checkout | `/checkout/:bookingId` | Yes | P0 |
| C07 | Payment Result | `/payments/:id/result` | Yes | P0 |
| C08 | My Tickets | `/me/tickets` | Yes | P0 |
| C09 | Booking Detail | `/me/bookings/:code` | Yes | P1 |
| C10 | Refund Request | `/me/bookings/:id/refund` | Yes | P1 |
| C11 | Login | `/login` | No | P0 |
| C12 | Register | `/register` | No | P0 |
| C13 | Forgot Password | `/forgot-password` | No | P1 |
| C14 | Reset Password | `/reset-password` | No | P1 |
| C15 | Profile | `/me/profile` | Yes | P1 |
| C16 | User Dashboard | `/me` | Yes (`CUSTOMER`) | P1 |
| C17 | Booking History | `/me/bookings` | Yes (`CUSTOMER`) | P1 |
| C18 | Blog điện ảnh | `/goc-dien-anh`, `/goc-dien-anh/:articleId` | No | P1 |

---

## 5.2. Staff screens

| ID | Screen | Route | Priority |
|---|---|---|---|
| S01 | QR Scanner | `/staff/scanner` | P1 |
| S02 | Manual Ticket Lookup | `/staff/tickets` | P1 |
| S03 | Scan History | `/staff/scans` | P1 |

---

## 5.3. Admin screens

| ID | Screen | Route | Priority |
|---|---|---|---|
| A01 | Dashboard | `/admin` | P1 |
| A02 | Movies | `/admin/movies` | P1 |
| A02b | Home Banners | `/admin/banners` | P1 |
| A02c | Góc điện ảnh | `/admin/articles` | P1 |
| A03 | Cinemas | `/admin/cinemas` | P1 |
| A04 | Auditoriums & Seats | `/admin/auditoriums` | P1 |
| A05 | Showtimes | `/admin/showtimes` | P1 |
| A06 | Pricing | `/admin/pricing` | P1 |
| A07 | Bookings | `/admin/bookings` | P1 |
| A08 | Payments | `/admin/payments` | P1 |
| A09 | Refunds | `/admin/refunds` | P1 |
| A10 | Vouchers | `/admin/vouchers` | P1 |
| A11 | Users | `/admin/users` | P1 |
| A12 | Reports | `/admin/reports` | P1 |

---

# 6. Visual Direction

LAK sử dụng phong cách **light cinema**:

- nền sáng;
- nhiều khoảng trắng;
- card tối giản;
- typography rõ;
- ảnh phim tạo cảm giác điện ảnh;
- màu đỏ dùng làm brand accent và CTA;
- không sử dụng nền tối toàn trang.

Mục tiêu:

- nhanh;
- rõ;
- đáng tin cậy;
- hiện đại;
- không tạo cảm giác quá nặng hoặc quá nhiều hiệu ứng.

---

# 7. Design Tokens

## 7.1. Color

| Token | Value | Usage |
|---|---|---|
| `primary` | `#E11D48` | CTA, brand, selected seat |
| `primary-hover` | `#BE123C` | Hover |
| `primary-soft` | `#FFF1F2` | Active navigation, badge |
| `background` | `#F8FAFC` | Page background |
| `surface` | `#FFFFFF` | Card, modal, header |
| `text-primary` | `#0F172A` | Heading, main content |
| `text-secondary` | `#475569` | Supporting content |
| `text-muted` | `#64748B` | Metadata, placeholder có contrast trên nền trắng/sáng |
| `primary-text` | `#BE123C` | Chữ brand trên nền primary-soft |
| `control-border` | `#64748B` | Viền nhận diện input/select |
| `border` | `#E2E8F0` | Border |
| `success` | `#16A34A` | Success |
| `warning` | `#D97706` | Warning |
| `error` | `#DC2626` | Error |
| `info` | `#2563EB` | Informational state |

Primary chỉ dùng cho hành động quan trọng và brand accent.

---

## 7.2. Typography

```css
font-family: "Be Vietnam Pro", Inter, system-ui, sans-serif;
```

| Level | Size | Weight |
|---|---:|---:|
| Display | `40/48px` | 700 |
| H1 | `32/40px` | 700 |
| H2 | `24/32px` | 600 |
| H3 | `20/28px` | 600 |
| Body | `16/24px` | 400 |
| Small | `14/20px` | 400–500 |
| Caption | `12/16px` | 500 |

Mobile H1:

```text
28–30px
```

Không dùng quá ba mức font-weight trên cùng một screen nếu không cần thiết.

---

## 7.3. Spacing

Hệ spacing:

```text
4
8
12
16
24
32
48
64
```

Không tạo spacing ngẫu nhiên ngoài hệ trên trừ trường hợp component đặc biệt.

---

## 7.4. Radius

| Component | Radius |
|---|---:|
| Input | `8px` |
| Button | `8px` |
| Card | `12px` |
| Modal | `16px` |
| Drawer | `16px` |
| Badge | `999px` |

---

## 7.5. Shadow

Shadow chỉ dùng khi:

- hover card;
- modal;
- dropdown;
- sticky/floating layer.

Không dùng shadow dày cho card thông thường.

---

# 8. Layout System

## 8.1. Global

- Max container: `1200–1280px`.
- Desktop: 12-column grid.
- Desktop gutter: `24px`.
- Tablet gutter: `20px`.
- Mobile horizontal padding: `16px`.
- Desktop header: `72px`.
- Mobile header: `64px`.

---

## 8.2. Breakpoints

| Breakpoint | Target |
|---|---|
| `< 640px` | Mobile |
| `640–767px` | Large mobile |
| `768–1023px` | Tablet |
| `1024–1279px` | Desktop |
| `≥ 1280px` | Large desktop |

---

# 9. Navigation

## 9.1. Customer header

Desktop:

```text
Logo | Phim ▾ | Góc điện ảnh ▾ | Tìm kiếm | vi/en | Tài khoản
```

Yêu cầu:

- sticky nhẹ khi scroll;
- khách bắt đầu đặt vé từ thanh mua vé nhanh cạnh banner hoặc từ phim;
- các nhóm xổ xuống mở bằng nút có `aria-expanded`. Escape đóng nhóm và trả focus về nút;
- CTA hoặc navigation active không dùng quá nhiều accent màu.
- sau khi đăng nhập, nút đỏ `Tài khoản` mở menu gồm `Dashboard` và `Đăng xuất`. Khách hàng có thêm `Vé của tôi`, `Hồ sơ` và `Hóa đơn` (`Billing`);
- bộ chọn ngôn ngữ gọn gồm cờ, mã `VI` hoặc `EN` và mũi tên mở menu;
- ô tìm phim mở bảng kết quả ngay bên dưới từ hai ký tự, tối đa năm phim theo dữ liệu catalog. Enter hoặc liên kết cuối bảng mở danh sách đầy đủ của phim đang chiếu và sắp chiếu. Escape đóng bảng và đưa focus về ô tìm hoặc nút mở trên mobile;
- `Dashboard` dẫn đến `/me` với `CUSTOMER`, `/staff` với `TICKET_STAFF`, và `/admin` với `CINEMA_MANAGER` hoặc `SUPER_ADMIN`.

Mobile:

```text
Logo | Tìm kiếm | Menu | vi/en | Tài khoản
```

Menu mobile chứa các nhóm điều hướng. Menu tài khoản dùng chung các lối vào như desktop.

Footer công khai có ba nhóm liên kết Giới thiệu, Góc điện ảnh và Hỗ trợ cùng nhận diện LAK Cinema. Nhóm Giới thiệu mở bốn trang nội dung LAK tại `/ve-chung-toi`, `/thoa-thuan-su-dung`, `/quy-che-hoat-dong` và `/chinh-sach-bao-mat`.

---

## 9.2. Admin navigation

Sidebar khoảng `240px`.

```text
Dashboard
Phim
Rạp & phòng
Suất chiếu
Bảng giá
Booking
Thanh toán
Hoàn tiền
Voucher
Người dùng
Báo cáo
```

Active item dùng `primary-soft`.

---

## 9.3. Staff navigation

```text
Quét QR
Nhập mã vé
Lịch sử quét
Chi nhánh
```

Ưu tiên mobile.

---

# 10. Core Booking Flow

```text
Movie Discovery
      ↓
Movie Detail
      ↓
Select Cinema / Date / Showtime
      ↓
Authentication if required
      ↓
Seat Selection
      ↓
Seat Hold confirmed
      ↓
Checkout
      ↓
Create Payment
      ↓
External Payment Provider
      ↓
Payment Verification
      ├─ SUCCESS → Ticket
      ├─ PENDING → Verification state
      ├─ FAILED → Safe retry
      └─ LATE → Refund processing
```

Frontend không tự suy đoán trạng thái payment.

---

# 11. Customer Screen Specifications

# C01 — Home

Banner chính lấy từ `/api/home/banners`. Banner hoạt động nằm giữa trên nền trắng, hai mép desktop có ảnh xem trước khi có nhiều slide. Banner phim có tên, thông tin ngắn và CTA dưới ảnh. Trailer có controls và phát theo thao tác người xem. Người xem đổi banner bằng hai mũi tên. Loading có skeleton, lỗi có retry, danh sách rỗng thì bỏ hero.


## Objective

Giúp người dùng nhanh chóng:

- tìm phim;
- xem phim đang chiếu;
- xem phim sắp chiếu;
- bắt đầu booking.

## Desktop composition

```text
┌──────────────────────────────────────────────────────────────┐
│ Header                                                       │
├──────────────────────────────────────────────────────────────┤
│ Mép ảnh trước     Banner chính          Mép ảnh kế          │
├──────────────────────────────────────────────────────────────┤
│ Phim ▼ | Rạp ▼ | Ngày ▼ | Suất ▼ | Mua vé nhanh            │
├──────────────────────────────────────────────────────────────┤
│ Phim    Đang chiếu / Sắp chiếu                    Tất cả →  │
│ [Movie] [Movie] [Movie] [Movie]                             │
├──────────────────────────────────────────────────────────────┤
│ Blog điện ảnh                                    Tất cả →  │
│ [Bài viết] [Bài viết] [Bài viết]                           │
├──────────────────────────────────────────────────────────────┤
│ Footer                                                      │
└──────────────────────────────────────────────────────────────┘
```

## Hero

Thanh mua vé nhanh có viền đỏ và gối lên một phần mép dưới banner. Bốn bước có số từ 1 đến 4. Danh sách phim và rạp luôn mở xuống dưới, hiển thị tối đa năm lựa chọn cùng lúc và cuộn để xem phần còn lại. Trên mobile thanh hiển thị theo hai cột khi đủ chiều rộng và nút mua vé chiếm một hàng. Trạng thái tải, lỗi và thử lại của suất chiếu được đọc từ API hiện tại. Khu vực phim hiển thị tối đa hai hàng. Tab đang chọn đổi màu chữ và có gạch dưới, nội dung đổi với hiệu ứng ngắn theo tùy chọn giảm chuyển động.

## Movie Card

- poster `2:3`;
- title tối đa hai dòng;
- age rating;
- genre;
- duration;
- CTA `Đặt vé`.

Desktop:

```text
4–5 cards / row
```

Mobile:

```text
2 cards / row
```

## States

- loading → skeleton;
- no featured movie → bỏ hero, không để empty block;
- no movies → informative empty state;
- API failure → retry.

---

# C18 — Blog điện ảnh

Trang chủ giới thiệu tối đa ba bài mới. Menu Góc điện ảnh chỉ có lối vào Blog điện ảnh. Blog có danh sách phân trang, sắp bài mới nhất trước. Mỗi bài có tiêu đề, tóm tắt, ngày xuất bản và ảnh bìa nếu có. Trang chi tiết ưu tiên một cột đọc với lối quay về Blog và liên kết nguồn nếu có. Danh sách và chi tiết có trạng thái tải, rỗng hoặc lỗi tương ứng.

---

# C02 — Movie List

## Objective

Tìm phim đang chiếu hoặc sắp chiếu nhanh chóng.

Trang `/movies` áp dụng thể loại ngay khi chọn. Tìm theo tên tự cập nhật URL và kết quả sau khi người dùng ngừng gõ. Bộ lọc thể loại trên mobile tự đóng sau khi chọn.

## Content

- tab `Đang chiếu`;
- tab `Sắp chiếu`;
- search;
- genre filter;
- date filter;
- age rating filter.

Desktop filter:

```text
[Search________________] [Genre ▼] [Date ▼] [Age ▼]
```

Mobile:

```text
[Search________________] [Filter]
```

Filter mở drawer.

## UX rules

- filter state lưu trong URL;
- quay lại từ Movie Detail vẫn giữ filter;
- skeleton khi loading;
- empty state khi không có kết quả.

---

# C03 — Movie Detail

## Desktop composition

```text
┌──────────────────────────────────────────────────────────────┐
│ Breadcrumb                                                   │
├────────────────┬─────────────────────────────────────────────┤
│ Poster         │ Title                                       │
│                │ age / genre / duration                      │
│                │ release date                                │
│                │ description                                 │
│                │ [Watch trailer] [Choose showtime]           │
└────────────────┴─────────────────────────────────────────────┘

Showtimes
[Date tabs]
[Cinema groups]
```

Poster khoảng `300px`.

## Mobile

- poster;
- metadata;
- description;
- expandable description;
- CTA `Chọn suất chiếu` cuộn đến lịch chiếu bên dưới phần mô tả.

## Content

- title;
- age rating;
- genre;
- duration;
- release date;
- director nếu có;
- country nếu có;
- cast nếu có;
- description;
- trailer;
- age restriction notice nếu cần.

Lịch chiếu nằm ngay dưới khối thông tin/mô tả phim trên `/movies/:id`. CTA `Chọn suất chiếu` cuộn đến khối này. Ngày và rạp lấy từ availability API; chỉ hiển thị suất đang mở bán, giờ theo `Asia/Ho_Chi_Minh`, định dạng phòng và giá vé thấp nhất theo loại ghế. Khi chưa có dữ liệu credits hoặc suất mở bán, hiển thị trạng thái cập nhật/trống thay vì giả lập. Phim `ARCHIVED` không hiển thị công khai; Super Admin lưu trữ sau khi xử lý các suất còn mở bán.

---

# C04 — Showtime Selection

## Objective

Chọn suất chiếu phù hợp với ít thao tác nhất.

## Layout

```text
[Date 1] [Date 2] [Date 3] [Date 4] ...

Cinema A
10:30   13:20   16:10   20:00

Cinema B
09:45   12:15   18:30
```

Showtime Chip hiển thị:

- start time;
- screen format;
- price from.

## Rules

- group theo cinema;
- chỉ hiển thị showtime còn mở bán do API trả về;
- low availability có badge nếu dữ liệu backend hỗ trợ;
- nhớ cinema được chọn gần nhất;
- đổi cinema không yêu cầu chọn lại movie.

---

# C05 — Seat Selection

## Objective

Giúp người dùng hiểu chính xác:

- ghế nào có thể chọn;
- ghế nào không thể chọn;
- ghế nào đang được giữ;
- thời gian hold còn lại;
- tổng tiền hiện tại.

Đây là màn hình UX có priority cao nhất.

## Desktop composition

```text
┌───────────────────────────────────────────────────────────────┐
│ Movie · Cinema · Room · Showtime                Hold 04:32   │
├──────────────────────────────────────┬────────────────────────┤
│                                      │ Booking Summary        │
│                SCREEN                │                        │
│                                      │ A5 · VIP    90.000 ₫  │
│      A1 A2 A3 A4 A5 A6 ...           │ A6 · VIP    90.000 ₫  │
│      B1 B2 B3 B4 B5 B6 ...           │                        │
│      C1 C2 C3 C4 C5 C6 ...           │ Total      180.000 ₫  │
│                                      │                        │
│      Seat Legend                     │ [ Continue ]           │
└──────────────────────────────────────┴────────────────────────┘
```

Seat map chiếm phần lớn viewport.

Booking Summary sticky bên phải.

## Mobile composition

```text
┌──────────────────────────────┐
│ ← Movie               04:32 │
├──────────────────────────────┤
│            SCREEN            │
│                              │
│       pan / pinch zoom       │
│                              │
│          seat map            │
│                              │
├──────────────────────────────┤
│ A5, A6        180.000 ₫      │
│          [ Continue ]        │
└──────────────────────────────┘
```

## Seat visual states

| State | UI |
|---|---|
| AVAILABLE | white + gray border |
| SELECTED | primary + check |
| HELD | light warning + clock |
| SOLD | gray + lock |
| BLOCKED | slash pattern/icon |
| VIP | badge/border |
| COUPLE | grouped/wide representation |

State không chỉ dựa vào color.

## Hold UX

- countdown chỉ bắt đầu khi backend xác nhận hold;
- countdown dùng server deadline;
- refresh không reset;
- chọn thêm ghế không kéo dài hold;
- ghế đôi toggle theo cặp;
- conflict chỉ rõ ghế bị conflict;
- WebSocket event kích hoạt REST sync, không thay thế source of truth.

## Failure states

### `409 Conflict`

```text
Một hoặc nhiều ghế vừa được người khác giữ.
```

Highlight ghế liên quan và đồng bộ lại seat map.

### `410 Gone`

```text
Thời gian giữ ghế đã hết.
```

Reset selection dựa trên trạng thái mới từ backend.

### Network failure

Hiển thị warning:

```text
Không thể cập nhật trạng thái ghế. Đang thử kết nối lại.
```

Không giả định seat state.

---

# C06 — Checkout

Voucher nhập/preview ở C05 khi đang giữ ghế, trước POST checkout, theo source hiện tại. C06 và C09 chỉ đọc voucher/tổng tiền snapshot booking; không đổi mã trên booking đã tạo. Preview không giữ quota; nếu checkout mất quota, hiển thị lỗi tại input và giữ countdown. Khi checkout chưa chắc chắn, retry cùng key/payload, không cho đổi mã. Thiết kế backend/quota tại `docs/BE/design-systems.md` §9.7.

Đổi mã hoặc hold làm preview cũ mất hiệu lực; mã không trống phải được áp dụng trước khi xác nhận. Preview không dùng serverNow để đặt lại countdown. Nếu mất phản hồi checkout, hết countdown hoặc GET hold báo hết hạn không chứng minh checkout thất bại: vẫn cho retry key/payload đã lưu và khóa hủy hold/đổi mã đến khi POST checkout trả kết quả xác định.

## Objective

Người dùng xác minh booking và khởi tạo thanh toán an toàn.

## Desktop

```text
┌───────────────────────────────────┬───────────────────────────┐
│ Customer                          │ Order Summary             │
│ Voucher                           │ Movie                     │
│ Payment Method                    │ Cinema                    │
│                                   │ Showtime                  │
│                                   │ Seats                     │
│                                   │ Subtotal                  │
│                                   │ Discount                  │
│                                   │ Fee                       │
│                                   │ Total                     │
│                                   │                           │
│                                   │ [Pay 180.000 ₫]           │
└───────────────────────────────────┴───────────────────────────┘
```

## Rules

- countdown luôn visible;
- không yêu cầu nhập lại dữ liệu đã có;
- giá lấy từ backend;
- hiển thị giá từng seat;
- hiển thị discount;
- hiển thị fee;
- CTA chứa total amount.

Example:

```text
Thanh toán 180.000 ₫
```

## Submit behavior

Sau lần click:

- disable CTA;
- show loading;
- không cho double submit.

Retry phải giữ idempotency key.

Nếu user rời trang khi hold/payment còn active, hiển thị confirmation khi phù hợp.

---

# C07 — Payment Result

Frontend luôn gọi backend để xác nhận trạng thái.

Redirect URL từ payment provider không phải bằng chứng payment success.

## State machine

### VERIFYING

Title:

```text
Đang xác nhận thanh toán
```

Body:

```text
Giao dịch đang được xác nhận. Vui lòng không thanh toán lại.
```

### SUCCESS

Hiển thị:

- success state;
- booking code;
- ticket summary;
- CTA `Xem vé`.

### FAILED

Hiển thị:

- friendly reason nếu có;
- không expose internal error;
- retry nếu booking vẫn valid.

### PAYMENT_REVIEW

```text
Giao dịch đang được đối soát.
```

Không khuyến khích thanh toán lại.

### REFUND_PENDING

```text
Thanh toán được ghi nhận sau thời hạn. Hệ thống đang xử lý hoàn tiền.
```

### EXPIRED

```text
Phiên đặt vé đã hết hạn và ghế đã được giải phóng.
```

---

# C08 — My Tickets

## Tabs

```text
Sắp xem
Đã xem
Đã hủy / hoàn
```

## Ticket card

Hiển thị:

- poster;
- title;
- datetime;
- cinema;
- auditorium;
- seats;
- booking code;
- status;
- CTA `Xem vé`.

Upcoming ticket có thể có:

```text
Yêu cầu hoàn vé
```

nếu backend xác định đủ điều kiện.

---

# C09 — Booking Detail

Hiển thị:

- booking code;
- booking status;
- movie;
- cinema;
- room;
- showtime;
- seat snapshot;
- price snapshot;
- payment status;
- refund status;
- ticket status.

Không hiển thị raw provider payload hoặc internal identifiers không cần thiết.

---

# C10 — Refund Request

## Flow

```text
Eligibility
→ Reason
→ Refund Preview
→ Confirmation
→ Processing
```

## Content

- refund conditions;
- refund amount;
- voucher restoration status;
- reason selection.

Final confirmation phải mô tả rõ tác động.

## Result states

```text
Đã tiếp nhận
→ Đang xử lý
→ Đã hoàn
```

hoặc:

```text
Đã tiếp nhận
→ Đang xử lý
→ Hoàn thất bại
```

Không dùng `Đã hoàn tiền` khi mới tạo request.

---

# C11 / C12 — Authentication

## Login

Fields:

- email;
- password.

Actions:

- login;
- forgot password;
- register.

## Register

Fields tối thiểu:

- full name;
- email;
- password;
- confirm password.

Validation message đặt gần input.

Không dùng toast làm phương thức duy nhất để báo validation error.

## Profile và hóa đơn khách hàng

- `/me/profile` cho khách cập nhật họ tên, số điện thoại và ngày sinh; email chỉ đọc, thay đổi email và mật khẩu đi theo luồng xác thực riêng. Ngày sinh là tùy chọn và được dùng để cảnh báo phân loại phim.
- `/me/billing` lưu thông tin người nhận hóa đơn mặc định cho cá nhân hoặc doanh nghiệp, tách khỏi hồ sơ. Thông tin mặc định không phải hóa đơn đã phát hành.
- Tại checkout, khách có thể gửi yêu cầu hóa đơn cho booking đang chờ thanh toán; snapshot theo booking, không thay đổi sau khi rời trạng thái chờ thanh toán.
- Trang phim và checkout hiển thị phân loại tuổi. Checkout tính tuổi từ ngày sinh tự khai tại ngày chiếu theo `Asia/Ho_Chi_Minh`. Nếu không đủ tuổi hoặc chưa có ngày sinh, cảnh báo rõ bằng text nhưng vẫn cho phép mua; nhắc kiểm tra từng người xem khi mua hộ.

---

# C16 — User Dashboard

## Objective

Tạo một điểm bắt đầu duy nhất sau đăng nhập để khách hàng thấy việc cần làm trước, sau đó mới đến lịch sử và nội dung khám phá. Dashboard không thay thế My Tickets, Booking History hoặc Profile; nó chỉ tổng hợp và dẫn đến các màn chi tiết.

## Information hierarchy

1. **Có vấn đề:** suất chiếu bị hủy hoặc hoàn tiền cần hỗ trợ; suất bị hủy phải nổi bật vì vé không còn hiệu lực.
2. **Cần bạn xử lý:** chỉ booking còn hạn và backend xác nhận có thể tiếp tục thanh toán; CTA rõ ràng.
3. **Đang được xử lý:** đối soát thanh toán hoặc hoàn tiền; chỉ theo dõi, không thúc khách thanh toán/gửi yêu cầu mới.
4. **Vé sắp xem gần nhất:** suất chiếu tương lai chưa bị hủy, có ticket `VALID` và booking `PAID`.
5. **Thao tác nhanh:** Vé của tôi, Lịch sử đặt vé, Đặt vé mới, Hồ sơ. Thông tin hóa đơn nằm trong Hồ sơ; Tìm rạp đã có navigation công khai.
6. **Đặt vé gần đây:** tối đa 5 booking mới nhất, trạng thái bằng ngôn ngữ khách hàng, không hiện enum backend.

## State and data rules

- `GET /api/me/bookings` là nguồn dữ liệu cho booking/ticket summary và chỉ trả dữ liệu của tài khoản đang xác thực.
- Không tải hoặc lưu QR ở Dashboard. QR chỉ được lấy khi khách mở chi tiết vé.
- Sắp xếp, trạng thái booking, payment, refund và ticket phải dựa trên dữ liệu backend; client không tự suy diễn một giao dịch đã thành công.
- `showtimeStatus` quyết định cảnh báo hủy suất và loại vé khỏi Vé sắp xem; `canResumePayment` do backend tính từ deadline, showtime và payment mới nhất, không suy đoán ở client.
- `REFUND_FAILED` dùng copy an toàn như `Cần hỗ trợ xử lý hoàn tiền`, không yêu cầu khách tạo refund mới.
- Dashboard không tải block Phim đang chiếu; Home xử lý discovery và `Đặt vé mới` dẫn vào danh sách phim.

## Loading, empty and error

- Dùng skeleton cho dữ liệu tài khoản; các nhóm trạng thái không có item được ẩn, không gắn nhãn `Cần bạn xử lý` cho việc đang chạy trong hệ thống.
- Không có vé sắp xem: hiển thị CTA `Khám phá phim`.
- Lỗi dữ liệu tài khoản: hiển thị lỗi inline và `Thử lại`; không hiển thị dữ liệu cũ như dữ liệu vừa cập nhật nếu không có nhãn.

## Responsive and accessibility

- Desktop dùng main column cho việc cần xử lý/vé sắp xem và side column cho thao tác nhanh; mobile xếp một cột theo đúng thứ tự ưu tiên.
- Mỗi card có heading hoặc accessible name; icon không đứng một mình để truyền đạt trạng thái.
- Toàn bộ CTA có vùng bấm tối thiểu 44×44px và focus visible.

## API readiness

`GET /api/me/bookings` cung cấp `createdAt`, trạng thái booking/payment/refund/ticket/showtime và `canResumePayment` cho owner. Dashboard tải lại khi cửa sổ lấy focus; CTA checkout vẫn để backend kiểm tra lại tại thời điểm thao tác. Không gọi API admin hoặc suy trạng thái từ redirect.

---

# C17 — Booking History

## Objective

Cho phép khách hàng tra cứu toàn bộ booking của chính mình, kể cả booking chưa phát hành vé, đã hết hạn, bị hủy hoặc đang hoàn tiền. Màn này khác My Tickets: My Tickets tổ chức theo ticket và hành trình xem phim, còn Booking History tổ chức theo booking và trạng thái giao dịch.

## Filters and list content

- bộ lọc trạng thái: `Tất cả`, `Có vấn đề`, `Cần bạn xử lý`, `Đang được xử lý`, `Hoàn tất / đã đóng`;
- khoảng thời gian theo ngày tạo booking, hiển thị theo `Asia/Ho_Chi_Minh`;
- tìm theo booking code, trim và áp dụng khi submit bộ lọc;
- mỗi item gồm booking code, phim, rạp/phòng, suất chiếu, ghế, thời điểm đặt và booking status;
- payment/refund/ticket status chỉ hiển thị khi API trả về authoritative summary;
- CTA dẫn đến vé nếu đã phát hành, hoặc checkout nếu backend cho phép tiếp tục thanh toán; các booking khác chỉ hiển thị trạng thái và chi tiết tóm tắt trong card. Không hứa một route chi tiết booking chưa tồn tại.

## Data, pagination and security

- Dùng `GET /api/me/bookings`; API chỉ trả booking thuộc tài khoản hiện tại và không chứa QR payload.
- Phiên bản hiện tại lọc/sắp xếp trên danh sách owner từ API, không hiển thị pagination giả. Khi dữ liệu tăng, bổ sung server-side filter/pagination và metadata trước khi hiển thị trang.
- URL giữ filter có thể chia sẻ trong cùng phiên, nhưng không đưa email, payment reference hoặc dữ liệu nhạy cảm vào query string.
- Refresh/retry chỉ đọc lại danh sách, không tạo lại booking hoặc payment.

Read model đã có `createdAt`, payment/refund summary, `showtimeStatus` và `canResumePayment`; chưa có pagination metadata. Bộ lọc ngày dùng ngày tạo booking theo `Asia/Ho_Chi_Minh`.

## States

- Loading giữ ổn định chiều cao danh sách bằng skeleton.
- Empty toàn bộ: `Bạn chưa có booking nào` + CTA `Khám phá phim`.
- Empty theo bộ lọc: `Không có booking khớp bộ lọc` + action `Xóa bộ lọc`.
- Lỗi tải: giữ filter hiện tại, hiển thị lỗi inline và `Thử lại`.
- Trên mobile, item chuyển thành card; không ẩn booking status hoặc action cần xử lý.

---

# 12. Staff Screen Specifications

# S01 — QR Scanner

Ưu tiên mobile/PWA.

## Composition

```text
┌────────────────────────────┐
│ LAK · Cinema A             │
├────────────────────────────┤
│                            │
│          CAMERA            │
│                            │
│                            │
├────────────────────────────┤
│ [Flash] [Nhập mã thủ công] │
└────────────────────────────┘
```

## Scan results

| Result | UX |
|---|---|
| VALID | success + movie + seat |
| USED | warning + previous scan time |
| WRONG_CINEMA | error + expected cinema |
| NOT_FOUND | error |
| EXPIRED | error / manager flow if applicable |

Không chỉ dùng âm thanh.

---

# S02 — Manual Ticket Lookup

Input:

```text
Ticket code / Booking code
```

Output:

- movie;
- showtime;
- seat;
- cinema;
- status;
- thao tác xác thực riêng khi backend xác nhận vé hợp lệ và đang trong khung giờ soát vé.

---

# S03 — Scan History

Danh sách:

- ticket code;
- time;
- scanner;
- result.

Lọc theo khoảng ngày Việt Nam, mặc định hôm nay. Lịch sử hiển thị mỗi lần quét thành công một dòng theo contract vé. Kết quả quét lại hoặc sai rạp được phản hồi ở màn soát vé.

---

# 13. Admin UI Guidelines

Admin ưu tiên:

- data clarity;
- thao tác nhanh;
- mật độ vừa phải;
- confirmation rõ với destructive action.

## Data Table Pattern

```text
[Title]                            [Primary Action]

[Search________________] [Filter ▼] [Filter ▼]

┌───────────────────────────────────────────────────────┐
│ Column | Column | Status | ... | Actions             │
├───────────────────────────────────────────────────────┤
│ ...                                                   │
└───────────────────────────────────────────────────────┘

                    Pagination
```

Rules:

- sticky table header nếu bảng dài;
- filters phía trên;
- status dùng badge;
- row actions gom vào menu;
- không đặt nhiều button trực tiếp mỗi row;
- destructive actions cần confirmation.

---

# A01 — Admin Dashboard

## Access and cinema scope

| Role | Quyền xem Dashboard | Cinema filter |
|---|---|---|
| `SUPER_ADMIN` | Toàn hệ thống | `Tất cả chi nhánh` hoặc một chi nhánh |
| `CINEMA_MANAGER` | Chỉ các chi nhánh được gán | Khóa vào một chi nhánh nếu chỉ có một; nếu có nhiều chỉ được chọn trong scope |
| `TICKET_STAFF` | Không | Không hiển thị route/menu Admin Dashboard |
| `CUSTOMER` | Không | Dùng User Dashboard `/me` |

Frontend guard chỉ hỗ trợ UX. Backend phải kiểm tra role và cinema scope cho mọi request, kể cả khi người dùng sửa `cinemaId` trên URL.

## Filters

- Date range mặc định `Hôm nay`; preset gồm `Hôm nay`, `7 ngày`, `30 ngày`, `Tháng này`, `Tùy chọn`.
- `from` và `to` là ngày lịch bao gồm cả hai đầu theo `Asia/Ho_Chi_Minh`; range tối đa 366 ngày theo API hiện tại.
- Cinema filter tuân theo bảng quyền phía trên; lựa chọn `Tất cả` luôn có nghĩa là toàn bộ **scope được phép**, không phải toàn hệ thống với manager.
- Khi đổi filter, giữ dữ liệu cũ có nhãn `Đang cập nhật` cho đến khi dữ liệu mới thành công; chống stale response khi đổi filter liên tiếp.
- Filter áp dụng thống nhất cho KPI theo kỳ, biểu đồ và bảng xếp hạng. Các operational backlog phải ghi rõ `Hiện tại` và chỉ theo cinema scope, không bị hiểu là số phát sinh trong date range.

## Metric definitions

| Metric | Cách tính và mốc thời gian |
|---|---|
| Doanh thu ròng | Tổng payment đã xác minh thành công theo `paidAt` trong kỳ trừ refund `REFUNDED` theo `refundedAt` trong kỳ; VND số nguyên. Không tính initiated/pending/failed hoặc refund chưa hoàn tất. |
| Booking thành công | Số payment `SUCCESS` duy nhất theo `paidAt` trong kỳ; unique index bảo đảm mỗi booking tối đa một payment thành công. Booking đã hoàn tiền vẫn thuộc số giao dịch thành công lịch sử. |
| Ghế đã bán | Tổng `booking_items` của booking có payment `SUCCESS` theo `paidAt` trong kỳ. Đây là số ghế bán gộp theo giao dịch, không giảm khi refund về sau và không đếm ticket entity (một ticket có thể gồm nhiều ghế). |
| Tỷ lệ lấp đầy | Snapshot `SOLD / số ghế không BLOCKED` của các suất `SCHEDULED` bắt đầu trong kỳ × 100; suất `CANCELLED` bị loại. Mẫu số 0 hiển thị `0%`. |
| Operational Alerts | Snapshot hiện tại theo cinema scope, không phụ thuộc date range: `PAYMENT_REVIEW`, `PENDING_PAYMENT` quá `payment_deadline`, refund `REQUESTED` quá SLA, `REFUND_FAILED`, suất hủy còn booking chưa chốt, booking `PAID` thiếu ticket. Tổng booking cần chú ý đếm mỗi booking một lần dù thuộc nhiều nhóm. |

Nếu read model backend dùng một mốc thời gian khác, API contract và tài liệu này phải được cập nhật cùng nhau. Frontend không tự tính lại KPI từ danh sách phân trang.

## Widgets and drill-down

- KPI cards: doanh thu ròng, booking thành công, ghế đã bán, tỷ lệ lấp đầy. Ba KPI giao dịch đầu có delta với kỳ liền trước cùng số ngày; khi mẫu kỳ trước ≤ 0 chỉ hiển thị giá trị nền, không tính phần trăm gây hiểu nhầm.
- Operational Alerts đứng trước phần phân tích, ghi nhãn `Hiện tại`; `PENDING_PAYMENT` còn hạn không phải cảnh báo. SLA refund mặc định 24 giờ từ `requested_at`, cấu hình bằng `app.reporting.refund-sla-hours`.
- Revenue chart dùng cùng date/cinema filter; mỗi điểm có ngày theo `Asia/Ho_Chi_Minh`, doanh thu ròng và số ghế. Với tùy chọn > 30 ngày, UI chỉ vẽ 30 ngày cuối và ghi rõ phạm vi hiển thị; API vẫn trả đủ ngày để reconciliation.
- Top Movies xếp theo doanh thu ròng trong kỳ, có số ghế bán gộp làm chỉ số phụ. Refund hôm nay của giao dịch kỳ trước có thể khiến doanh thu phim trong kỳ âm.
- Không đặt Top Showtimes trên Dashboard; Reports là nơi phân tích suất chiếu.
- Click Operational Alert dẫn tới danh sách booking/refund với `exception`, `status`, `overdue` và `cinemaId` tương ứng; backend áp lại cinema scope và cùng ngưỡng SLA. Dashboard không cung cấp thao tác sửa trực tiếp dữ liệu giao dịch.
- Không dựng Top Movies từ bảng phân trang. Widget dùng cùng reporting read model với KPI.

## Loading, empty, error and reconciliation

- Dùng skeleton đúng kích thước KPI/chart để tránh layout shift; refresh giữ dữ liệu cũ và báo `Đang cập nhật`.
- Không có giao dịch trong kỳ: KPI bằng 0, chart hiển thị zero/empty state và vẫn giữ filter.
- Lỗi tải một widget không làm trắng toàn Dashboard; hiển thị lỗi inline và retry cho vùng lỗi.
- Hiển thị `Cập nhật lúc HH:mm` từ thời điểm nhận response; không giả làm realtime nếu không có cơ chế đồng bộ.
- Tổng theo ngày của revenue chart phải reconciliation với KPI doanh thu ròng trong cùng filter; nếu lệch, UI hiển thị trạng thái dữ liệu chưa đồng bộ và không che giấu sai lệch.

## API readiness

`GET /api/admin/reports/summary` trả `netRevenue`, `bookings`, `seatsSold`, `occupancyPercent`, `previousPeriod`, `daily`, `alerts`, `topMovies`, `asOf`. `from`/`to` là ngày bao gồm theo giờ Việt Nam. Revenue dùng payment `paid_at` trừ refund `refunded_at`; `daily` được điền cả ngày không giao dịch và tổng bằng KPI. `alerts` là snapshot tại `asOf`, chỉ theo cinema scope. Manager không có cinema assignment bị từ chối; scope rỗng không được diễn giải là toàn hệ thống ngoại trừ `SUPER_ADMIN`.

Không hiển thị chart nếu metric đơn giản có thể trình bày rõ hơn bằng KPI card hoặc danh sách.

---

# A02 — Movie Management


Filters dùng dữ liệu phim thật đã được backend cấp và được giữ trên URL: tìm theo tên, lọc trạng thái (`Đang chiếu`, `Sắp chiếu`, `Đã lưu trữ`) và thể loại. Khi không khớp, hiển thị trạng thái tìm kiếm rỗng thay vì danh sách giả lập.

Media chỉ chọn tệp từ thiết bị, không có ô nhập URL: poster nhận JPEG/PNG/WebP, trailer nhận MP4/WebM; mỗi tệp tối đa 3 MB. UI báo lỗi trước khi upload nhưng backend vẫn là lớp kiểm tra quyết định.

Table:

- poster;
- title;
- release date;
- duration;
- age rating;
- status;
- actions.

Actions:

- create;
- edit;
- manage genre;
- media;
- release status.

---

# A02b — Quản lý banner (`/admin/banners`)

Chỉ Super Admin thấy mục này. Danh sách có ảnh xem trước, phim hoặc mô tả quảng cáo, loại, trạng thái, lịch, nút lên/xuống, sửa và lưu trữ. Form cho phép không chọn phim khi tạo banner ảnh quảng cáo; trường mô tả ảnh khi đó là bắt buộc. Quảng cáo hiển thị toàn ảnh và không có CTA/liên kết. Banner video cần chọn phim có trailer đã tải ở trang Phim. Form còn có tải ảnh Cloudinary, trạng thái, thứ tự và khoảng thời gian theo giờ địa phương. Hiển thị loading, empty, lỗi và khóa thao tác trong lúc lưu. Lỗi xung đột phiên bản yêu cầu tải lại trước khi sửa tiếp.

---

# A02c — Quản lý Blog điện ảnh (`/admin/articles`)

Super Admin xem bài theo trạng thái, mở bài đã xuất bản và tạo hoặc sửa bài trong dialog. Form gồm tiêu đề, tóm tắt, nội dung văn bản, ảnh bìa và liên kết nguồn tùy chọn. Từ bản nháp có thể lưu nháp hoặc xuất bản. Với bài công khai, thao tác lưu giữ trạng thái xuất bản và thao tác gỡ đưa bài về nháp. Xung đột phiên bản yêu cầu mở lại bài trước khi sửa tiếp.

---

# A03 — Cinema Management

Filters dùng dữ liệu rạp trong cinema scope do backend trả về: tìm theo tên/địa chỉ/thành phố, lọc thành phố và trạng thái. Filter được giữ trên URL; manager không thể dùng filter để vượt cinema scope.

Table:

- cinema;
- city;
- status;
- number of auditoriums.

Cinema detail:

- address;
- auditorium list;
- operational status.

LAK-211: route `/admin/cinemas/:cinemaId` có tab Tổng quan/Phòng & ghế/Nhân sự. Tổng quan hiển thị trạng thái, địa chỉ, scope manager, số phòng/ghế/nhân viên; manager không đi qua mục Tài khoản quản trị hệ thống. Nhân sự có tìm kiếm/status/position và phân trang, form mã bất biến/tên/vị trí/ngày vào làm/status; thay trạng thái phải xác nhận, conflict phải tải bản mới trước khi lưu lại. Nhân viên không có trường email đăng nhập/password/role. Tạo rạp bởi SA yêu cầu thông tin manager và mật khẩu khởi tạo; không hiển thị lại password trong kết quả. Chi nhánh legacy thiếu manager phải có nhãn rõ và chỉ SA được bổ sung.

Mọi trang quản trị dùng header/gutter chung (16px mobile, 24px tablet, 32px desktop), h1 28–32px; bảng 14px, padding ô 12×16px, số tiền căn phải/tabular-nums, trạng thái có chữ và badge theo ý nghĩa. Text-muted dùng #64748B; chữ trên primary-soft dùng primary-text #BE123C. Thông báo lỗi an toàn có retry; filter/page nằm trên URL; menu mobile/dialog giữ focus, Escape, trả focus và khóa cuộn nền.

---

# A04 — Auditorium & Seat Layout

Seat layout editor phải:

- giữ row/seat label rõ;
- phân biệt seat type;
- hỗ trợ couple seat pair;
- cảnh báo thay đổi có thể ảnh hưởng dữ liệu liên quan.

Không cho UI tạo seat pair không hợp lệ.

---

# A05 — Showtime Management

Calendar/list view.

Fields:

- movie;
- auditorium;
- start time;
- end time;
- sales close time;
- status.

Conflict phải được trình bày rõ.

Không chỉ hiện lỗi generic.

---

# A06 — Pricing

Pricing UI phải cho thấy:

- price profile;
- effective time;
- seat type;
- screen format;
- day/time rule;
- priority;
- resulting price.

Khi có override showtime, UI phải hiển thị rõ đây là override.

---

# A07 — Booking Management

Search:

- booking code;
- email;
- phone.

Filters:

- status;
- cinema;
- date.

Booking detail chỉ cho thao tác nghiệp vụ được định nghĩa, không cho sửa transaction data trực tiếp.

---

# A08 — Payment Management

Hiển thị:

- booking;
- provider;
- amount;
- status;
- created time;
- paid time;
- transaction reference.

Không hiển thị secret hoặc raw signature.

---

# A09 — Refund Management

Statuses:

- REQUESTED;
- PROCESSING;
- REFUNDED;
- FAILED;
- MANUAL_REVIEW nếu backend có.

Các action thủ công cần confirmation và audit expectation.

---

# A10 — Voucher Management

SUPER_ADMIN only. Form có FIXED/PERCENT, minimum/cap, window UTC hiển thị giờ Việt Nam, quota tổng/user và tập phim/rạp. Code bất biến; điều kiện khóa sau lượt redemption đầu, usage_count chỉ đọc. Conflict version yêu cầu tải lại, ACTIVE/INACTIVE theo server; hết hạn là nhãn thời gian, không state DB mới. Table/filter/pagination theo URL; form/confirmation hỗ trợ focus, keyboard, mobile, loading/error/retry và copy Việt/Anh.

Hiển thị:

- code;
- discount;
- date range;
- usage;
- per-user limit;
- status.

---

# A11 — User Management

Hiển thị:

- name;
- email;
- role;
- account status;
- cinema scope nếu staff;
- actions.

Lock/unlock phải có confirmation.

---

# A12 — Reports

Breakdown DAY/MOVIE/CINEMA/SHOWTIME và bảng voucher riêng; filter date/cinema/movie/group trên URL, scope do backend cấp. KPI dùng totals toàn filter, không cộng một trang. CSV toàn filter trong giới hạn server, hiện busy/cancel/retry, không lưu file JSON lỗi. Nhãn phân biệt paidAt/refundedAt/startAt và redeemedAt/restoredAt; occupancy không áp cho voucher, net âm là hợp lệ.

Màn Reports đã có tab doanh thu/voucher, KPI, chart dữ liệu trang hiện tại và bảng phân trang. Chart ghi rõ phạm vi trang; KPI luôn toàn filter. Date/cinema/movie/group và page nằm trên URL, dashboard drill-down dùng filter của snapshot đang hiển thị. Tùy chọn phim đọc từ `/api/admin/reports/movies`, gồm lịch sử archived đúng scope, phân trang và nút tải thêm. Refresh cùng filter giữ snapshot cũ có nhãn khi mất mạng; 401/403 xóa dữ liệu cache. Mobile dùng filter drawer, keyboard tab/focus và bảng cuộn ngang. CSV cạnh bộ lọc xuất toàn filter đã áp dụng (không page/size), tối đa 10.000 dòng; có busy/cancel/retry, thông báo limit/rate/timeout/sai quyền an toàn. Axios kiểm tra content type, không tải JSON lỗi; đổi filter/tab hoặc unmount hủy request, bỏ response cũ và dọn object URL. Cancel browser không bảo đảm dừng server tạo artifact.

### Audit — `/admin/audit` (màn P1 bổ sung)

Bảng chỉ đọc với time/cinema/action/actor/entity/requestId filter và pagination; detail drawer hiển thị metadata allowlist. Manager chỉ CINEMA trong scope, global/unknown chỉ SA. Có loading/empty/error/retry, keyboard/focus/mobile; link entity và CSV áp cùng quyền, không hiển thị PII hoặc token.

Reports là màn phân tích chi tiết và breakdown; Admin Dashboard chỉ là snapshot vận hành và lối tắt drill-down. Hai màn phải dùng cùng định nghĩa metric, timezone và cinema scope.

Core report dimensions:

- time;
- movie;
- cinema.

Core metrics:

- revenue;
- seats sold (gross units from paid booking items, not ticket entities);
- bookings;
- occupancy.

Timezone hiển thị theo `Asia/Ho_Chi_Minh`.

`SUPER_ADMIN` có thể báo cáo toàn hệ thống hoặc từng chi nhánh; `CINEMA_MANAGER` chỉ thấy dữ liệu trong các chi nhánh được gán. Không hiển thị tùy chọn ngoài scope rồi chờ backend từ chối.

---

# 14. Component Contracts

# 14.1. Button

Variants:

```text
Primary
Secondary
Outline
Ghost
Danger
```

States:

```text
Default
Hover
Focus
Active
Disabled
Loading
```

Minimum height:

```text
44px
```

Loading không làm thay đổi width đột ngột.

---

# 14.2. Input

States:

- default;
- focus;
- disabled;
- error;
- success nếu cần.

Mỗi input phải có label.

Error message đặt gần field.

---

# 14.3. MovieCard

## Content

- poster;
- age rating;
- title;
- genre;
- duration;
- CTA.

## States

- loading;
- default;
- hover;
- unavailable nếu applicable.

Poster ratio:

```text
2:3
```

---

# 14.4. ShowtimeChip

## Content

- start time;
- screen format;
- starting price.

## States

- available;
- selected;
- low availability;
- closed.

Closed:

- visually muted;
- disabled;
- vẫn readable.

---

# 14.5. Seat

## Data contract

```text
seatNumber
row
seatType
state
selected
disabled
pairId
```

## Seat types

```text
STANDARD
VIP
COUPLE
```

## Business states

```text
AVAILABLE
HELD
SOLD
BLOCKED
```

## Accessibility

Example:

```text
Ghế A5, loại VIP, còn trống
```

Minimum interactive target:

```text
44 × 44px
```

Couple seat phải toggle cùng cặp.

---

# 14.6. SeatGroup

Responsibilities:

- maintain row alignment;
- show row labels;
- show walkway spacing;
- group couple seats;
- support zoom/pan on mobile.

Không tự quyết định seat business state.

---

# 14.7. BookingSummary

## Content

- movie;
- cinema;
- auditorium;
- showtime;
- seats;
- subtotal;
- discount;
- fee;
- total;
- countdown.

Desktop:

```text
sticky sidebar
```

Mobile:

```text
bottom sheet / sticky bottom summary
```

---

# 14.8. Countdown

Props conceptually:

```text
deadline
serverNow
warningThreshold
```

Không lấy refresh time làm deadline mới.

States:

- normal;
- warning;
- expired.

---

# 14.9. StatusBadge

Badge luôn có text.

Không chỉ dùng màu.

Examples:

```text
Đã thanh toán
Chờ thanh toán
Đang hoàn tiền
Đã sử dụng
```

---

# 14.10. QR Ticket

Hiển thị:

- QR;
- ticket code;
- movie;
- time;
- cinema;
- auditorium;
- seats;
- ticket status.

QR phải có:

- nền trắng;
- đủ quiet zone;
- kích thước dễ scan.

---

# 14.11. Modal / Confirmation Dialog

Modal:

- focus trap;
- Esc đóng được nếu không phải critical non-dismissible state;
- return focus về trigger sau khi đóng.

Destructive dialog phải có:

- action;
- consequence;
- explicit confirmation.

---

# 14.12. Toast

Toast dùng cho:

- confirmation ngắn;
- non-blocking feedback.

Không dùng toast làm nơi duy nhất hiển thị:

- validation;
- critical payment state;
- critical booking error.

---

# 14.13. Skeleton

Skeleton phải giữ gần đúng layout cuối.

Không gây layout shift lớn.

---

# 14.14. Empty State

Bao gồm:

- title;
- explanation;
- CTA nếu có next action.

Ví dụ:

```text
Bạn chưa có vé sắp xem.
```

---

# 14.15. Error State

Bao gồm:

- user-friendly explanation;
- retry nếu safe;
- navigation fallback nếu cần.

Không expose:

- stack trace;
- SQL error;
- internal exception;
- provider secret;
- internal implementation detail.

---

# 15. Global State Matrix

Mỗi màn P0 phải đánh giá các trạng thái sau.

| State | Required |
|---|---|
| Initial | Yes |
| Loading | Yes |
| Success | Yes |
| Empty | When applicable |
| Validation Error | When applicable |
| API Error | Yes |
| Network Failure | Yes |
| Unauthorized | Protected screens |
| Forbidden | Role-scoped screens |
| Conflict `409` | Booking flow |
| Expired `410` | Hold/payment flow |
| Retry | Where operation is retry-safe |

---

# 16. Error Mapping

Frontend nên map lỗi theo semantic behavior.

| HTTP | UX |
|---|---|
| `400` | Request invalid / generic field error |
| `401` | Re-authenticate |
| `403` | Không đủ quyền |
| `409` | Conflict state |
| `410` | Resource/hold expired |
| `422` | Business validation error |
| `429` | Rate limited |

Không hiển thị HTTP code cho người dùng thông thường nếu không cần thiết.

---

# 17. Realtime UX

WebSocket chỉ dùng để thông báo thay đổi.

Pattern:

```text
WebSocket event
→ mark data stale
→ refetch authoritative REST resource
→ render new state
```

Nếu WebSocket disconnect:

- hiển thị warning nếu ảnh hưởng screen hiện tại;
- vẫn sử dụng REST;
- reconnect background.

Không khóa toàn bộ app vì mất WebSocket.

---

# 18. Responsive Transformation Rules

| Desktop | Mobile |
|---|---|
| Full header navigation | Compact navigation |
| Horizontal filter row | Filter drawer |
| Booking sidebar | Bottom sheet |
| Movie detail 2 columns | Stacked |
| Seat map fixed area | Pan + zoom |
| Admin table | Horizontal scroll / card when necessary |
| Inline CTA | Sticky bottom CTA when appropriate |

Không ẩn:

- price;
- booking status;
- hold countdown;
- payment state;

chỉ vì màn hình nhỏ.

---

# 19. Accessibility

## Required

- touch target minimum `44 × 44px`;
- normal text contrast ≥ `4.5:1`;
- visible focus ring;
- keyboard navigation;
- input labels;
- field-level errors;
- alt text;
- modal focus trap;
- Esc support;
- status not color-only;
- seat screen reader label;
- reduced motion support.

Suggested focus:

```css
outline: 2px solid #2563EB;
outline-offset: 2px;
```

---

# 20. Motion

| Element | Motion |
|---|---|
| Button | color transition `150ms` |
| Movie card | lift `2px` + light shadow |
| Seat selection | small scale `120ms` |
| Modal | fade + scale `200ms` |
| Drawer | slide `200ms` |
| Toast | short slide `200ms` |
| Loading | subtle skeleton |

Không dùng:

- strong parallax;
- complex 3D;
- fast auto carousel;
- animation everywhere;
- heavy shadow;
- excessive gradient.

Hỗ trợ:

```css
@media (prefers-reduced-motion: reduce)
```

---

# 21. Loading Strategy

## Page-level

Ưu tiên skeleton nếu cấu trúc nội dung đã biết.

## Button-level

Button loading:

- giữ width;
- disable repeated action;
- có loading indicator;
- label vẫn có semantic meaning nếu cần.

## Payment

Payment verification sử dụng dedicated state, không dùng generic spinner vô thời hạn.

---

# 22. Empty State Strategy

Examples:

## Movie List

```text
Không tìm thấy phim phù hợp với bộ lọc.
```

Action:

```text
Xóa bộ lọc
```

## My Tickets

```text
Bạn chưa có vé sắp xem.
```

Action:

```text
Khám phá phim
```

## Admin Search

```text
Không có dữ liệu khớp với điều kiện tìm kiếm.
```

---

# 23. Confirmation Strategy

Bắt buộc confirmation đối với:

- cancel showtime;
- price change có ảnh hưởng;
- lock account;
- refund;
- destructive cinema/seat operation;
- leaving active booking flow nếu có nguy cơ mất hold.

Confirmation phải nói rõ hậu quả.

Không dùng:

```text
Bạn có chắc không?
```

mà không có context.

---

# 24. Content & Microcopy Guidelines

## Voice

- rõ;
- ngắn;
- trung tính;
- không technical.

## Good

```text
Ghế A5 vừa được người khác giữ. Vui lòng chọn ghế khác.
```

## Avoid

```text
409 CONFLICT — showtimeSeat unavailable.
```

## Good

```text
Giao dịch đang được xác nhận. Vui lòng không thanh toán lại.
```

## Avoid

```text
Webhook chưa về.
```

---

# 25. Currency & Time Presentation

## Currency

VND hiển thị:

```text
180.000 ₫
```

Không hiển thị decimal không cần thiết.

## Time

Backend truyền thời gian UTC.

UI hiển thị theo:

```text
Asia/Ho_Chi_Minh
```

Showtime nên hiển thị:

```text
20:30
Thứ Sáu, 18/09
```

khi cần context ngày.

---

# 26. Search & Filter Guidelines

- filter state dùng URL khi có lợi;
- back/forward browser phải hoạt động hợp lý;
- clear-all filters dễ tìm;
- search debounce khi phù hợp;
- không search lại chỉ vì UI state không liên quan thay đổi.

---

# 27. Form Validation

Validation hierarchy:

```text
1. Client format validation
2. Backend business validation
3. Server state validation
```

Frontend không duplicate business rule phức tạp làm source of truth.

Field error đặt ngay dưới field.

Form-level error dùng khi lỗi không thuộc một field cụ thể.

---

# 28. Security-sensitive UX

Không hiển thị:

- raw access token;
- refresh token;
- QR raw secret outside intended QR rendering;
- payment secret;
- webhook payload;
- stack trace;
- internal SQL identifiers.

Các màn role-based không chỉ ẩn menu; backend vẫn phải enforce permission.

---

# 29. UX Priority

## Level 1 — Core Booking

- Home;
- Movie List;
- Movie Detail;
- Showtime Selection;
- Seat Selection;
- Checkout;
- Payment Result;
- My Tickets;
- Login/Register.

## Level 2 — Operations

- User Dashboard và Booking History;
- Admin Dashboard;
- Movie Management;
- Cinema/Room Management;
- Showtime Management;
- Booking/Payment/Refund Management;
- Staff Scanner.

## Level 3 — Refinement

- advanced tablet optimization;
- usability testing;
- refined micro-interactions;
- visual polish;
- additional reporting UX.

Loading, error, responsive và accessibility **không thuộc Level 3**. Chúng phải được xử lý cùng screen tương ứng.

---

# 30. UX Definition of Done

Một screen chỉ được xem là hoàn tất khi:

```text
[ ] Đúng screen specification.
[ ] Đúng design tokens.
[ ] Đúng navigation và role.
[ ] Desktop responsive.
[ ] Mobile responsive.
[ ] Loading state.
[ ] Empty state nếu applicable.
[ ] Error state.
[ ] Network failure handling.
[ ] Retry behavior an toàn.
[ ] Validation rõ.
[ ] Keyboard usable.
[ ] Focus visible.
[ ] Accessibility labels.
[ ] Không dùng màu làm tín hiệu duy nhất.
[ ] Business state khớp backend.
[ ] Không tự tính authoritative data ở frontend.
[ ] Không tạo duplicate action khi retry.
[ ] Không expose dữ liệu nhạy cảm.
[ ] Không có layout shift đáng kể khi loading.
```

---

# 31. Coding Agent Rules

Khi coding agent triển khai frontend, phải tuân thủ:

1. Không tự thêm business state ngoài contract backend.
2. Không tự tính authoritative ticket price.
3. Không reset countdown khi refresh.
4. Không coi WebSocket là source of truth.
5. Không coi payment redirect là payment success.
6. Không tạo duplicate booking/payment khi retry.
7. Không bỏ loading/error/empty states.
8. Không chỉ triển khai desktop.
9. Không bỏ keyboard/focus/accessibility.
10. Không tạo visual pattern mới nếu component đã tồn tại.
11. Reuse design tokens và component primitives.
12. Mọi destructive admin action phải có confirmation.
13. Mọi protected screen phải xử lý unauthorized/forbidden.
14. Không expose raw technical error ra UI.

---

# 32. Stakeholder Review Checklist

Stakeholder nên review từng màn theo các tiêu chí:

## Content

- thông tin nào cần xuất hiện?
- có thiếu dữ liệu quan trọng không?

## Flow

- người dùng có biết bước tiếp theo không?
- có bước nào dư không?

## Trust

- giá có rõ không?
- booking/payment status có rõ không?
- error có gây hiểu sai không?

## Visual

- hierarchy có rõ không?
- CTA chính có nổi bật đúng mức không?
- có quá nhiều thông tin không?

## Mobile

- thao tác có dễ bằng một tay không?
- CTA có dễ bấm không?
- critical state có luôn visible không?

---

# 33. Các màn hình cần usability test ưu tiên

## 1. Seat Selection

Rủi ro:

- hiểu sai trạng thái ghế;
- conflict;
- countdown;
- couple seat;
- mobile pan/zoom.

## 2. Checkout

Rủi ro:

- hiểu sai tổng tiền;
- voucher;
- countdown;
- accidental duplicate payment.

## 3. Payment Result

Rủi ro:

- user thanh toán lại khi payment pending;
- hiểu nhầm late payment;
- hiểu nhầm refund status.

---

# 34. Deliverables UI/UX tiếp theo

Sau tài liệu này, nên duy trì thêm:

```text
docs/
├── overview.md
├── BE/
│   └── design-systems.md
└── FE/
    ├── ui-ux.md
    ├── wireframes.md
    └── ui-flows.md
```

## `wireframes.md`

Ưu tiên wireframe:

```text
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
S01 QR Scanner
A01 Dashboard
A05 Showtime Management
A07 Booking Management
```

## `ui-flows.md`

Chỉ cần tách riêng nếu flow/state diagram trở nên đủ phức tạp.

Các flow nên mô tả:

- booking;
- seat conflict;
- payment;
- late payment;
- refund;
- ticket scan.

---

# 35. Kết luận

LAK sử dụng một design system chung nhưng có ba phong cách trình bày theo ngữ cảnh:

1. **Customer:** thoáng, trực quan, giàu hình ảnh và ưu tiên conversion.
2. **Admin:** rõ dữ liệu, thao tác nhanh, mật độ thông tin vừa phải.
3. **Staff:** tối giản, tập trung vào tốc độ và phản hồi tức thời.

UI phải luôn phản ánh đúng trạng thái nghiệp vụ của backend.

Ba nguyên tắc quan trọng nhất của toàn bộ trải nghiệm là:

```text
State clarity
Price transparency
Failure-safe booking
```

Một UI đẹp nhưng làm người dùng hiểu sai trạng thái ghế hoặc payment được xem là không đạt yêu cầu.

Một UI đúng nghiệp vụ nhưng khó sử dụng trên mobile hoặc không xử lý loading/error/accessibility cũng được xem là chưa hoàn tất.

# LAK Backend Architecture

Backend được tổ chức theo modular monolith. Mỗi business module sở hữu dữ liệu và implementation của chính nó; module khác chỉ được gọi qua application contract hoặc domain event contract.

## Business modules

`identity`, `authorization`, `catalog`, `cinema`, `showtime`, `reservation`, `booking`, `voucher`, `payment`, `refund`, `ticketing`, `notification`, `reporting` và `audit`.

`common` không phải business module. Package này chỉ chứa technical capability dùng chung như cấu hình, API error, request tracing và transactional outbox; không đặt business rule hoặc repository của business module vào đây.

## Cấu trúc module

```text
<module>/
├── api             HTTP/WebSocket adapter và request/response DTO
├── application     Use case, input/output port và contract gọi xuyên module
├── domain          Aggregate, value object, invariant và domain event
└── infrastructure  JPA repository, provider client và adapter kỹ thuật
```

Chiều phụ thuộc trong một module:

```text
api → application → domain
infrastructure → application/domain
```

- `domain` không phụ thuộc Spring, JPA, API, application hoặc infrastructure.
- `application` không phụ thuộc API hoặc infrastructure.
- `api` không truy cập infrastructure trực tiếp.
- Class thuộc `api`, `infrastructure` và domain implementation của một module không được module khác truy cập.
- Domain event dùng xuyên module đặt trong `domain.event`; application contract dùng xuyên module đặt trong `application` và không làm lộ JPA entity.
- Không tạo dependency cycle giữa các top-level module.

Các quy tắc trên được kiểm tra tự động trong `ArchitectureTests`.

## Voucher, audit và reporting

Booking xây eligibility context qua showtime/reservation contract rồi gọi voucher; voucher không gọi booking ngược chiều. Preview và redemption dùng chung evaluator; redemption có row lock/quota trong transaction checkout. Booking sở hữu terminal transition và gọi voucher để khôi phục quota; payment/refund không sửa bảng voucher.

AuditRecord là contract ghi theo scope snapshot tại thời điểm hành động, giữ overload cũ ở scope UNKNOWN để tương thích. Không join entity hiện tại để suy diễn quyền của log lịch sử.

AuditReadAuthorization là output port của audit do authorization triển khai, tránh vòng audit → authorization → audit. AuditCinemaVisibility do cinema triển khai chỉ kiểm tra FK có thể tham chiếu trong transaction request độc lập: rạp chưa nhìn thấy (ví dụ caller vừa tạo nhưng chưa commit) ghi UNKNOWN, tránh chờ transaction caller đang bị tạm dừng. Audit mutation vẫn dùng scope CINEMA trong transaction nghiệp vụ.

Hủy suất chỉ khóa row `showtimes` bằng `FOR UPDATE OF s`; không khóa các row cinema/movie/auditorium trong JOIN đọc label. Lock toàn JOIN có thể chặn FK rạp của audit request REQUIRES_NEW trong lúc transaction caller bị tạm dừng.

Reporting chi tiết là phần P1 chưa triển khai. Read contract thuộc application module dữ liệu, DTO nguồn không phụ thuộc reporting. Thiết kế baseline dùng payment/refund aggregate theo booking ID trong các batch có giới hạn, booking cung cấp dimension và item count, showtime cung cấp capacity/occupancy; reporting kết hợp theo dimension dưới REPEATABLE_READ. Query/count/totals dùng cùng predicate và snapshot. Không chuyển JOIN xuyên module sang adapter khác để né ownership. Nếu không đáp ứng giới hạn bộ nhớ/truy vấn đo được, cần thiết kế projection reporting qua outbox trước implementation; không tự chọn BI/materialized view. Summary SQL hiện hữu là debt cần xử lý khi làm LAK-200.8.

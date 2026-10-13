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

Reporting đã có summary/breakdown/voucher report. `ReportQueryService` và `ReportingMetricsCollector` trong application điều phối qua read port thuộc application của module nguồn; DTO nguồn không phụ thuộc reporting. Adapter JDBC chỉ đọc bảng sở hữu: booking + booking_items; payment; refund; showtime + showtime_seats; cinema + auditoriums; catalog labels; voucher + voucher_redemptions; ticket presence. SQL JOIN xuyên module của summary đã được thay bằng các port này, gồm cả operational alerts; không mở rộng refactor sang operations.

Mỗi query chạy REPEATABLE_READ read-only. Booking/dimension facts dùng keyset batch tối đa 500; DAY giữ tối đa 366 aggregate, các nhóm còn lại hoàn thiện từng dimension, cộng totals toàn filter và chỉ giữ tối đa 100 row của trang yêu cầu. Top Movies dùng heap tối đa 5. Cách này tăng số read query/batch để giữ ownership và bộ nhớ có giới hạn; số batch phụ thuộc lịch sử trong scope. Index và số đo fixture tại `reporting-query-performance.md`; chưa thay bằng projection/BI. V12 unique SUCCESS payment/booking bảo đảm multiple payment attempts không nhân booking/ghế/discount.

## CSV export (LAK-200.10)

ReportExport điều phối ReportExportSnapshot (read-only REPEATABLE_READ), dùng traversal của ReportingMetricsCollector với row consumer/count có giới hạn 10.000. SHOWTIME gom financial facts theo batch tối đa 500 suất thay vì một query cursor mỗi suất; bucket theo showtimeId, giữ signed metrics và các nhóm refund-only/capacity-only. Không thêm SQL xuyên module hoặc projection.

AuditExport dùng AuditQuery.export với predicate chung list, count trước và keyset `(created_at,id)` batch 500 trong cùng snapshot. Projection chỉ cột scalar allowlist; metadata JSON không được đọc. Common CsvEncoder chỉ encoding; CsvResponse chỉ response/header.

Artifact hoàn tất và read transaction đã kết thúc rồi ExportAudit mới ghi sự kiện bằng transaction độc lập (5 giây). Như vậy không INSERT trong transaction read-only, không ghi GENERATED nếu source query/encoding/commit thất bại. Audit thất bại làm request thất bại trước download. Artifact buffered có giới hạn thay vì StreamingResponseBody, tránh headers thành công sớm hoặc snapshot mất khi chuyển thread; không có artifact job/lưu trữ nền.

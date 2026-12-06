# Giám sát và xử lý sự cố LAK

## Bật giám sát trên staging

Dùng cùng project name, checkout, image tag và file môi trường như [quy trình staging](staging-deployment.md). Thêm biến từ [monitoring.env.example](../../infrastructure/monitoring.env.example). Đặt `LAK_GRAFANA_PASSWORD_FILE` trỏ tới file riêng chứa mật khẩu quản trị Grafana. Ghi file mật khẩu ASCII không có BOM hoặc xuống dòng cuối file (`Set-Content -NoNewline -Encoding ascii` trên PowerShell). Giữ file này và cấu hình webhook ngoài Git.

```powershell
function Ops {
    docker compose --env-file .env.staging -p lak-staging -f infrastructure/docker-compose.staging.yml -f infrastructure/docker-compose.monitoring.yml @args
    if ($LASTEXITCODE -ne 0) { throw "Compose staging monitoring failed (exit $LASTEXITCODE)" }
}

Ops config --quiet
Ops build
Ops up -d --no-build --wait --wait-timeout 180
Ops ps -a
```

- Grafana ở `http://127.0.0.1:13000`, dashboard **LAK Operations**. Prometheus và Alertmanager ở `http://127.0.0.1:19090` và `http://127.0.0.1:19093`. Các cổng quản trị bind vào loopback. Prometheus scrape `backend:9091/actuator/prometheus` qua mạng Compose. Cổng 9091 không publish và không nằm trong route proxy HTTPS.
- Mặc định Alertmanager hiển thị cảnh báo trong giao diện local. Để chuyển cảnh báo đến kênh trực, sao chép [cấu hình webhook](../../infrastructure/monitoring/alertmanager-webhook.yml.example) thành `alertmanager.yml` trong một thư mục riêng. Tạo `webhook.url` chứa URL đã được phê duyệt của receiver nhận định dạng webhook Alertmanager. Trỏ `LAK_ALERTMANAGER_DIR` đến thư mục này, chạy `Ops up -d --force-recreate alertmanager`, rồi xác nhận receiver nhận cả `firing` lẫn `resolved`.
- Giữ nguyên service backend, PostgreSQL và Redis của project staging khi thêm overlay. Cập nhật image từ checkout cần phát hành theo runbook LAK-102 trước khi dùng `--no-build`. Dashboard và rules được version hóa trong `infrastructure/monitoring`.

Các counter hold và payment chỉ ghi sau commit, nên retry idempotent không tăng số giao dịch. Tỷ lệ trên biểu đồ chia số sự kiện trong cùng cửa sổ 15 phút, có thể chịu ảnh hưởng bởi giao dịch đi qua ranh giới cửa sổ. PostgreSQL cung cấp snapshot hold, payment chờ xác nhận, refund và outbox mỗi 30 giây. Khi đọc thất bại, dashboard giữ số liệu cuối và `LakOperationalMetricsStale` báo dữ liệu quá 120 giây. Rule dùng snapshot chỉ đánh giá khi snapshot còn mới.

## dependency

`LakBackendUnreachable`, `LakDependencyDown` hoặc `LakOperationalMetricsStale`

1. Xem `Ops ps`, panel **Backend and dependencies**, tuổi snapshot ở Prometheus và mã HTTP `/api/health`. Endpoint readiness cho biết thành phần database/Redis đang lỗi. Xem log backend theo thời gian và `request_id`, không lấy nội dung giao dịch hoặc thông tin xác thực từ log.
2. Với Redis, kiểm tra đúng service và volume, rồi khôi phục kết nối, tài nguyên hoặc cấu hình xác thực đã được duyệt. Trong diễn tập, dùng `Ops stop redis` và `Ops start redis`. Với PostgreSQL, khôi phục service hoặc chuyển sang bản phục hồi theo [LAK-102](staging-deployment.md#phục-hồi-và-rollback).
3. Xác nhận `/api/health` trả 200 và cả hai phụ thuộc UP. Prometheus phải scrape được, timestamp của các nguồn phải cập nhật và receiver nhận `resolved`. PostgreSQL vẫn quyết định ghế và booking khi Redis lỗi.

## hold

`LakHoldExpiryBacklog`

1. Xem số ACTIVE và quá hạn, nhịp tạo/hết hạn, thời gian snapshot và log job hết hold. Đối chiếu `seat_holds.status`, `expires_at` và `showtime_seats.current_hold_id` bằng truy vấn chỉ đọc.
2. Khôi phục PostgreSQL hoặc tiến trình chạy expiry job. Kiểm tra Redis/WebSocket để client cập nhật lại từ REST. Tránh giải phóng ghế bằng thao tác cache vì nguồn quyết định nằm ở PostgreSQL.
3. Xác nhận backlog về 0, ghế hết hold tải lại đúng trạng thái và một hold mới có thể thắng theo quy tắc giữ ghế hiện hành.

## payment

`LakPaymentAwaitingCallback`, `LakLatePayment` hoặc `LakPaymentWebhookErrors`

1. Bắt đầu bằng `payment_id`, `booking_code` hoặc `request_id` từ giao dịch được phép tra cứu. Đối chiếu `payments`, `payment_events`, `bookings`, ghế và vé bằng quyền chỉ đọc. `INITIATED` đã chờ ít nhất 2 phút hoặc qua deadline là tín hiệu cần kiểm tra callback, chưa chứng minh đã thu tiền.
2. Kiểm tra kết quả từ bên thanh toán, mã giao dịch, số tiền VND, chữ ký và deadline. Với staging, dùng callback sandbox đã ký từ fixture. Với nhà cung cấp thực, dùng cơ chế xác minh và gửi lại sự kiện chính thức, giữ provider event ID. Redirect của khách không xác nhận payment.
3. Đối chiếu số sự kiện được chấp nhận, số vé và trạng thái ghế sau khi gửi lại. Callback hợp lệ trong cửa sổ chỉ tạo một vé. Callback đến trễ đi vào luồng xem xét và hoàn tiền, không phát hành vé. Xác nhận số giao dịch chờ callback giảm và cảnh báo gửi `resolved`.

## refund

`LakRefundNeedsAttention`

1. Xem volume retry, lỗi cuối, `attempt_count` và `next_attempt_at`. Đối chiếu số tiền và mã hoàn với nhà cung cấp trước khi thử lại để tránh hoàn trùng.
2. Khôi phục lỗi phụ thuộc hoặc quyền API. Nếu đúng điều kiện retry thủ công, dùng thao tác thử lại trong quản trị hoàn tiền theo phạm vi rạp. Giữ nguyên mã hoàn trong quá trình đối chiếu.
3. Xác nhận trạng thái backend cuối cùng, kết quả bên cung cấp và tồn đọng giảm. Nếu vẫn không xác định được giao dịch hoàn, chuyển ca cho người có quyền đối soát.

## outbox

`LakOutboxBacklog`

1. Xem tuổi event cũ nhất, số pending, email pending và dead letter. Đối chiếu `event_type`, `status`, `retry_count`, `available_at` và `last_error_code`. Payload có thể chứa thông tin khách, nên dùng các trường chẩn đoán trên.
2. Kiểm tra dispatcher, provider email, mạng và cấu hình handler. Sau khi phụ thuộc trở lại, cho retry tiến hành theo backoff. Event dead letter cần kiểm tra handler, idempotency và lịch sử trước khi quyết định xử lý lại.
3. Xác nhận event mới được publish, tuổi hàng chờ giảm và lỗi gửi giảm. Với email, đối chiếu số lần gửi từ metric/provider và kiểm tra vé vẫn xem được trong tài khoản.

## alerting

`LakAlertDeliveryFailed`

1. Kiểm tra Prometheus target `alertmanager` và trạng thái Alertmanager. Xác nhận route và receiver đã được chọn, webhook URL file đọc được và giao nhận HTTP hoạt động. Không dùng tài khoản khách thật cho probe.
2. Nếu receiver lỗi, dùng giao diện Alertmanager để theo dõi cảnh báo trong lúc sửa kết nối. Khi khôi phục, xác nhận một cảnh báo kiểm thử tới receiver và thông báo resolved cũng được chuyển đi.

## Diễn tập staging ngày 2026-12-06

- Docker Compose staging riêng dùng PostgreSQL, Redis và dữ liệu sandbox. Prometheus thu số liệu mới từ cả bốn nguồn PostgreSQL. Grafana mở dashboard **LAK Operations** với 7 panel sau xác thực. Đường dẫn `/actuator/prometheus` qua HTTPS staging không trả nội dung scrape.
- Dừng Redis làm `/api/health` trả HTTP 503 với Redis DOWN và PostgreSQL UP. Sau khi khởi động Redis, HTTPS trả lại 200. Webhook diễn tập nhận cả `firing` và `resolved` của `LakDependencyDown`, mỗi lần trả HTTP 204.
- Để kiểm tra cảnh báo đối soát, đưa thời điểm tạo của một payment fixture về trước 3 phút, giữ nguyên deadline đặt vé. Khi webhook diễn tập nhận `LakPaymentAwaitingCallback` ở trạng thái `firing`, payment còn `INITIATED` và chưa có vé. Gửi lại cùng callback sandbox đã ký hai lần và đối chiếu được payment `SUCCESS`, booking `PAID`, một payment event và một vé hợp lệ. Số payment chờ callback về 0 và webhook nhận `resolved`.
- `promtool check config` và `amtool check-config` đạt. Receiver HTTP nội bộ xác nhận chuyển phát đầu cuối trên môi trường thử. Kênh trực chính thức cần endpoint được phê duyệt và một lần xác nhận nhận cảnh báo sau khi kết nối.

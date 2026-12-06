# Docker staging và phục hồi PostgreSQL

## Khởi động staging

Dùng checkout của commit cần triển khai. [Compose staging](../../infrastructure/docker-compose.staging.yml) dựng Spring Boot và Nginx chạy non-root. Nginx phục vụ SPA, chuyển tiếp API và WebSocket cùng origin. Compose chỉ publish cổng HTTPS của Nginx, mặc định trên loopback. PostgreSQL, Redis và backend dùng mạng nội bộ của project.

1. Sao chép [staging.env.example](../../infrastructure/staging.env.example) ra file riêng, ví dụ `.env.staging`. Dùng giá trị bí mật riêng cho staging. Ba secret JWT, QR và webhook phải khác nhau, dài ít nhất 32 byte và đạt [production security gate](operations-configuration.md#production-security-gate-lak-100).
2. Đặt `LAK_REVISION` bằng `git rev-parse HEAD` và chọn `LAK_IMAGE_TAG` riêng cho bản dựng. Đặt `LAK_ORIGIN` là origin HTTPS hoàn chỉnh, gồm cổng nếu có. Origin được ghi vào bundle frontend, nên đổi origin cần build lại frontend. `LAK_TLS_DIR` là đường dẫn tuyệt đối đến thư mục chứa `tls.crt` và `tls.key`. Certificate phải khớp hostname và key phải đọc được bởi UID 101 trong container Nginx. Dùng CA staging hoặc certificate tự ký được tin cậy trong máy thử nghiệm.
3. Chạy từ thư mục gốc bằng PowerShell. Giữ rõ tên project và env file để thao tác vào staging.

```powershell
function Stage {
    docker compose --env-file .env.staging -p lak-staging -f infrastructure/docker-compose.staging.yml @args
    if ($LASTEXITCODE -ne 0) { throw "Compose staging failed (exit $LASTEXITCODE)" }
}

Stage build
Stage up -d --no-build --wait --wait-timeout 180
Stage ps -a
```

`migrate` chạy Flyway 12.4 với tài khoản `lak_flyway`, từ migration đã theo dõi trong checkout triển khai. `grants` cấp quyền sau khi Flyway thành công. Backend chạy profile `prod` với `lak_runtime`, sau cả hai job và khi Redis healthy. Sửa migration bằng version mới và giữ phiên bản Flyway CLI đồng bộ với Spring Boot. Script bootstrap PostgreSQL chỉ áp dụng khi khởi tạo volume mới. Nếu khởi động lại một volume đã có, quản lý mật khẩu DB qua quy trình đổi mật khẩu của PostgreSQL và cập nhật cấu hình tương ứng.

Kiểm tra HTTPS `/login` và `/api/health` từ origin đã cấu hình bằng client tin cậy CA staging. Backend readiness kiểm tra PostgreSQL và Redis qua `/api/health`, còn frontend health check xác nhận Nginx phục vụ HTTPS. Profile `prod` tắt seed demo và route xác nhận sandbox local. Nghiệm thu giao dịch trên staging có thể dùng callback sandbox được ký từ fixture theo LAK-104.

Bật dashboard và cảnh báo theo [runbook LAK-103](incident-runbook.md) khi cần giám sát staging.

## Nâng cấp và sao lưu

Ghi lại commit, tag hoặc digest frontend/backend đang chạy và version schema. Build trước image mới, sau đó dừng ingress và backend trong cửa sổ bảo trì. Dừng backend giúp ngừng cả worker và job ghi dữ liệu trong thời gian chụp backup.

```powershell
Stage stop frontend backend
Stage exec -T postgres pg_dump -U lak_admin -Fc -f /tmp/lak-pre-upgrade.dump lak
$archive = Join-Path ([IO.Path]::GetTempPath()) ("lak-pre-upgrade-{0:yyyyMMdd-HHmmss}.dump" -f (Get-Date))
Stage cp postgres:/tmp/lak-pre-upgrade.dump $archive
Get-FileHash $archive -Algorithm SHA256
Stage exec -T postgres rm /tmp/lak-pre-upgrade.dump
# Sau khi chuyển sang checkout và tag mới, chạy trên cùng project staging.
Stage up -d --no-build --wait --wait-timeout 180 backend
```

Lưu dump và checksum ở nơi hạn chế truy cập, ngoài Git. Flyway và cấp quyền hoàn tất trước khi backend khởi động. Kiểm tra readiness của backend, version schema, log migration và số lượng hoặc fingerprint các bản ghi giao dịch. Sau đó chạy `Stage up -d --no-build --no-deps --wait frontend` và kiểm tra HTTPS.

## Phục hồi và rollback

- **Schema tương thích với bản cũ.** Dừng frontend/backend, đặt `LAK_IMAGE_TAG` về bản đã lưu, rồi chạy `Stage up -d --no-build --no-deps --wait --wait-timeout 180 backend frontend`. Kiểm tra lại readiness và HTTPS. `--no-deps` giữ PostgreSQL và Redis hiện tại, đồng thời bỏ qua các job migration khi đổi image. Chỉ dùng cách này sau khi xác nhận schema tương thích.
- **Schema cần quay về điểm trước nâng cấp.** Dừng ingress và worker, giữ lại volume nguồn để điều tra. Chọn project phục hồi mới, dùng checkout và image tương thích với dump. Hai kịch bản có thể phục hồi vào môi trường cô lập trước khi quyết định chuyển traffic. Khởi tạo PostgreSQL trống với hai role cùng tên. Kiểm tra checksum, rồi restore bằng `--exit-on-error --single-transaction`. Dùng Redis volume mới vì PostgreSQL quyết định trạng thái giao dịch.
- Backup logic khôi phục về thời điểm chụp dump. Giữ cửa sổ tạm ngừng ghi cho đến khi xác nhận phiên bản có thể phục vụ, hoặc đối soát riêng mọi giao dịch phát sinh sau thời điểm backup trước khi đổi traffic.

```powershell
function Recovery {
    docker compose --env-file .env.staging -p lak-recovery -f infrastructure/docker-compose.staging.yml @args
    if ($LASTEXITCODE -ne 0) { throw "Compose recovery failed (exit $LASTEXITCODE)" }
}

Recovery up -d --wait postgres
Recovery exec -T postgres psql -X -U lak_admin -d lak -c "SELECT to_regclass('public.flyway_schema_history') IS NULL AS empty_schema"
# Tiếp tục khi truy vấn trả t trên database mới.
Recovery cp $archive postgres:/tmp/lak-pre-upgrade.dump
Recovery exec -T postgres pg_restore -U lak_admin -d lak --exit-on-error --single-transaction /tmp/lak-pre-upgrade.dump
Recovery exec -T postgres rm /tmp/lak-pre-upgrade.dump
Recovery exec -T postgres psql -X -U lak_admin -d lak -c "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1"
```

Kiểm tra version và dữ liệu trên bản phục hồi trước khi khởi động ứng dụng tương thích. Giữ nguồn cũ và bản backup cho đến khi hoàn tất đối chiếu. Đặt cổng khác cho project phục hồi nếu cả hai frontend cùng chạy.

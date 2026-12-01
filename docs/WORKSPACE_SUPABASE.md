# Workspace, email và Supabase dev/test

HANARE giữ hệ thống đăng nhập JWT. Spring Boot dùng các bảng projects, project_members và project_invitations. Migration Flyway V31 thu hồi mã mời chung của phiên bản cũ. Thành viên đã tham gia giữ vai trò hiện có.

## Cấu hình dịch vụ

Dùng một project Supabase dành cho phát triển hoặc kiểm thử. Trong bảng điều khiển, lấy host, cổng và username PostgreSQL từ mục Connect (kết nối trực tiếp hoặc Session pooler). Máy dùng JDK 21 và Node phù hợp với package.json. Sao chép .env.example thành .env tại gốc, điền URL JDBC, username, mật khẩu DB và JWT secret ngẫu nhiên riêng. Các giá trị chỉ cấp cho backend. Giữ schema hanare_test_* ở ngoài danh sách exposed schemas của Supabase Data API.

Điền host, cổng, username, mật khẩu SMTP và địa chỉ gửi mà nhà cung cấp đã xác minh. Ví dụ trong .env.example dùng cổng 587, xác thực và STARTTLS. HANARE_WEB_ORIGIN là URL frontend mà người được mời mở được. Khi dùng origin khác localhost, đặt HANARE_CORS_ALLOWED_ORIGINS tương ứng. Với frontend chạy Vite trên máy, cổng mặc định là 5173.

## Địa chỉ gửi thư chung cho HANARE

Điền HANARE_SMTP_HOST, HANARE_SMTP_PORT, HANARE_SMTP_USER, HANARE_SMTP_PASSWORD và HANARE_MAIL_FROM trong .env ở gốc dự án. Dùng địa chỉ gửi đã được dịch vụ SMTP xác minh. Với Gmail, dùng smtp.gmail.com, cổng 587, địa chỉ Gmail gửi và Mật khẩu ứng dụng của tài khoản gửi. Người dùng HANARE đăng ký bình thường. Trưởng nhóm bấm Mời thành viên trong Workspace để gửi từ địa chỉ chung.

Chạy .\run-local-db-test.ps1 -CheckMailConfig để kiểm tra các trường cấu hình. Lệnh này không kết nối dịch vụ email. Dừng backend local đang dùng cổng 8080 rồi chạy .\run-local-db-test.ps1 -SharedMail để dùng SMTP thật với PostgreSQL nhúng. Link mở trên máy đang chạy HANARE nếu bạn dùng origin local.

## Khởi động và nạp lại dữ liệu

### PostgreSQL nhúng trên máy

Chạy `.\run-local-db-test.ps1` từ thư mục dự án để khởi động backend demo. Chạy `.\run-local-db-test.ps1 -Verify` để kiểm tra migration, dữ liệu mẫu và luồng nghiệm thu trên các cơ sở dữ liệu PostgreSQL mới, độc lập với backend đang mở. Dùng JDK 21 qua JAVA_HOME hoặc HANARE_LOCAL_JAVA_HOME trong .env.

Mỗi lần mở backend demo, ứng dụng tạo một database nhúng mới, áp dụng Flyway rồi nạp dữ liệu mẫu. Muốn reset bản demo, dừng backend và chạy lại script. Bản dữ liệu mới có ID và link mời riêng. Đăng nhập `tl@hanare.demo` để xem cả hai Workspace, hoặc `duc@hanare.demo` để kiểm tra tài khoản chỉ thuộc một Workspace. Dùng mật khẩu demo `Demo@1234`.

### Supabase dev/test

Từ PowerShell ở gốc dự án chạy `.\run-supabase-test.ps1 -Seed`. Script kết nối bằng TLS, chạy Flyway rồi nạp dữ liệu demo vào schema test riêng. API demo chỉ lắng nghe ở 127.0.0.1. Frontend chạy bằng `npm ci` rồi `npm run dev` trong FE. Lấy thông tin tài khoản giả từ GET /api/v1/demo/accounts. Test gửi thư bằng tài khoản có hộp thư thật và mở link khi đăng nhập đúng email đó.

Khởi động lại cùng schema sẽ dùng lại bộ seed hoàn chỉnh. Để bắt đầu từ trạng thái sạch, quản trị viên chuẩn bị một schema test rỗng do tài khoản backend sở hữu, rồi chạy `.\run-supabase-test.ps1 -Seed -Schema hanare_test_run02` với tên schema đó. Cách này cũng dùng được sau một lần seed bị ngắt. Chạy script không có -Seed để dùng đồng hồ thực tế. Tài khoản và link mẫu dùng đồng hồ demo tháng 11/2026.

Muốn chạy test độc lập với Supabase, chạy `.\mvnw.cmd test` trong BE. Mỗi lớp test tích hợp dùng PostgreSQL nhúng. Chạy `npm test -- --run` và `npm run build` trong FE.

## Bộ dữ liệu

- **Nhóm Lập trình Web** có một trưởng nhóm và bốn thành viên. Có ba mức khó, các trạng thái duyệt kế hoạch, đề xuất đổi hạn đang chờ, kỳ đã đóng và đang mở, báo cáo đủ/thiếu, task quá hạn, task đã hoàn tất và task chuyển kỳ.
- **Kiểm thử bàn giao** có các lời mời đã chấp nhận, chờ, từ chối và hết hạn. Đức thuộc nhóm đầu và đã từ chối nhóm thứ hai. Bốn task bàn giao có nhiều người đề nghị, một Helper được chọn. Dữ liệu thể hiện các trạng thái chưa nộp, chờ duyệt, yêu cầu sửa và nghiệm thu. Dùng Bảo để xem task của Helper.
- Trong chế độ demo, seed tạo lời mời cho địa chỉ giả trực tiếp trong DB rồi dùng API thật để chấp nhận hoặc từ chối. Seed không gửi mail tới các địa chỉ này.

## API của phần lời mời

| Thao tác | API dưới /api/v1 |
|---|---|
| TL gửi hoặc xem danh sách lời mời | POST hoặc GET /groups/{id}/invitations. POST nhận JSON có thuộc tính email |
| TL hủy lời mời | DELETE /groups/{id}/invitations/{inviteId} |
| Người nhận đã đăng nhập xem tên nhóm và người mời | GET /invites/{code} |
| Chấp nhận hoặc từ chối | POST /invites/{code}/accept hoặc /decline |

Thời hạn là 14 ngày. Lời mời hủy, hết hạn hoặc đã dùng không thể tạo membership. Khi muốn gửi lại, TL hủy lời mời đang chờ và gửi lời mời mới. Lỗi SMTP trả về HTTP 503 và hoàn tác bản ghi để có thể gửi lại.

## Checklist nghiệm thu trên máy

| Kịch bản | Kết quả |
|---|---|
| Tạo nhóm có LEAD, người ngoài không đọc được nhóm và Member không thể mời | Đạt qua GroupTest |
| Gửi thư, nhận nội dung qua SMTP trên máy, dùng đúng link để tham gia | Đạt qua GroupTest với SMTP loopback |
| Từ chối, sai email, hết hạn, hủy, mời trùng, chấp nhận hai lần hoặc đồng thời | Đạt qua GroupTest trên PostgreSQL nhúng |
| Lỗi SMTP và thử gửi lại | Đạt, transaction đầu được hoàn tác |
| Migration và nạp lại seed, hai nhóm, tài khoản, cảnh báo và điểm mẫu | Đạt qua MigrationTest và DemoTest |
| Bàn giao cùng task, chọn Helper, yêu cầu sửa, nghiệm thu và chống cộng trùng | Đạt qua AcceptanceE2ETest và HelpFlowTest |
| Frontend tạo nhóm, gửi email và mở lời mời sau đăng nhập | Đạt qua Vitest |
| Spring Boot đọc/ghi trên Supabase của nhóm | Project hanare-dev-test đã tạo. Theo phạm vi local, chưa cấp quyền, chạy migration hay nạp dữ liệu lên project. |
| Nhận thư tại hộp thư bên ngoài | Bỏ qua bước này theo yêu cầu. Luồng SMTP cục bộ đã đạt. |

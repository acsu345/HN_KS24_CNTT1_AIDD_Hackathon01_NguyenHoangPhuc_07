# AGENT_RULES.md

Quy ước bắt buộc khi phát triển và kiểm thử dự án `clinicq-booking/`.

## 1. Tech Stack & Cổng (Ports)
- **Backend**: Java 17 (`backend/build.gradle`), Spring Boot `3.3.5` (Spring Web, Spring Data JPA, MySQL Connector/J), Gradle Wrapper (`gradlew.bat` / `./gradlew`).
  - Cổng mặc định: `8080` (`server.port=8080` trong `backend/src/main/resources/application.properties`).
  - Phải chạy backend từ thư mục `clinicq-booking/backend/` để `spring.config.import=optional:file:../.env[.properties]` đọc đúng `.env`.
- **Frontend**: React `18.3.1` + Vite `5.4.10` (`frontend/package.json`).
  - Cổng mặc định: `5173` (`frontend/vite.config.js`), proxy `/api` sang `http://localhost:8080`.
  - CORS backend (`CorsConfig.java`) cho phép origin `http://localhost:5173` với `GET, POST, PUT, DELETE, OPTIONS`.
- **Database**: MySQL `clinicq_db` (`utf8mb4_unicode_ci`), khởi tạo qua `database/init.sql`, Hibernate `spring.jpa.hibernate.ddl-auto=update`.

## 2. Ngày hệ thống (`CLINICQ_TODAY`)
- Giá trị mặc định trong `.env.example` và `application.properties`: `CLINICQ_TODAY=2026-12-23` (`clinicq.today=${CLINICQ_TODAY:2026-12-23}`).
- Mọi logic nghiệp vụ liên quan đến ngày hiện tại (tạo lịch, check-in, tính số ngày báo trước khi đổi lịch, `completed_date`) **phải** gọi `AppointmentService.getToday()` (đọc từ `clinicq.today`).
- **Cấm** dùng `LocalDate.now()`, `new Date()`, hoặc `CURDATE()` trong code/query nghiệp vụ.

## 3. Format lỗi API
- Mọi lỗi API (`400 Bad Request`, `404 Not Found`, `409 Conflict`) phải trả về JSON thống nhất theo `ApiErrorResponse`:
  ```json
  { "error": "..." }
  ```
- Throw `ApiException(HttpStatus, message)` để `GlobalExceptionHandler` serialize đúng định dạng; không trả stack trace hoặc cấu trúc lỗi mặc định khác của Spring.

## 4. Quy tắc làm tròn VND
- Mọi phép tính phần trăm ra tiền VND (phí đổi lịch 15%, giảm giá 10%) phải **làm tròn đến hàng nghìn** theo quy tắc nửa lên:
  - Phần lẻ `>= 500`: làm tròn lên nghìn kế tiếp (`34,500 -> 35,000`, `30,500 -> 31,000`).
  - Phần lẻ `< 500`: làm tròn xuống (`34,499 -> 34,000`).
- Công thức nguyên chuẩn (cho số tiền không âm): dùng `BigDecimal` với `RoundingMode.HALF_UP` tại bậc `1000` (hoặc chia nguyên `((value + 500) / 1000) * 1000` trên giá trị đã nhân chính xác, tránh sai số `double`).
- Phải tách thành helper dùng chung (ví dụ `roundToThousand(long amount)`), không lặp lại ở nhiều nơi.

## 5. Quy ước đặt tên
- Tên file, class, method, field, DTO, endpoint mới và tên bảng/cột DB mới phải dùng **tiếng Anh có nghĩa**:
  - Java/JS: `CamelCase` / `camelCase` (VD: `CheckInRequest`, `RescheduleAppointmentRequest`, `RescheduleHistory`, `RevenueReportResponse`).
  - SQL: `snake_case` (VD: `appointment_reschedule_history`, `previous_date`, `rescheduled_on`).
  - Endpoint dùng `POST` cho hành động (`.../check-in`, `.../reschedule`, `.../complete`) để tương thích sẵn với `CorsConfig`.

## 6. Ràng buộc an toàn & phạm vi tệp
- **Cấm hardcode dữ liệu mẫu** (bác sĩ, lịch hẹn, doanh thu) trong backend hoặc frontend; mọi dữ liệu phải đọc/ghi từ MySQL qua API.
- **Cấm chỉnh sửa hoặc commit** các tệp/thư mục nhạy cảm và sinh tự động: `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`. Chỉ tham chiếu cấu hình mẫu qua `.env.example`.
- Không thay đổi cấu trúc/dữ liệu seed sẵn có trong `database/init.sql` (22 lịch hẹn và 6 bác sĩ) làm sai lệch test case chuẩn.

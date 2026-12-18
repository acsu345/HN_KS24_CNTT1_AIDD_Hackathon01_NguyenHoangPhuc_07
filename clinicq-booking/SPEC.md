# SPEC.md

Đặc tả yêu cầu chức năng 4.1, 4.2, 4.3, quy tắc biên và thiết kế dữ liệu cho `clinicq-booking`.

---

## Mục 4.1: Tìm kiếm, lọc chuyên khoa và Check-in

### 1. Tìm tên bệnh nhân & lọc chuyên khoa
- **Endpoint**: `GET /api/appointments?status={status}&patient={patient}&specialty={specialty}`
- **Lọc `patient`**:
  - Trim khoảng trắng đầu/cuối (`patient.trim()`). Nếu sau khi trim là chuỗi rỗng, bỏ qua bộ lọc này.
  - Tìm kiếm **không phân biệt hoa/thường** theo chuỗi con trong `patient_name` (VD: `"nguyen"` và `" nguyen "` đều khớp `"Nguyen Van An"`).
- **Lọc `specialty`**:
  - Nếu có truyền và không rỗng: trim + đối chiếu với `Specialty` (`GENERAL`, `PEDIATRICS`, `DERMATOLOGY`).
  - Nếu giá trị không hợp lệ -> trả `400 Bad Request` (`{"error": "Invalid specialty filter"}`).
- **Lọc `status`**: giữ nguyên hành vi đối chiếu `AppointmentStatus`; sai giá trị -> `400 Bad Request` (`{"error": "Invalid status filter"}`).
- Kết hợp đồng thời các bộ lọc (`status`, `patient`, `specialty`) theo logic `AND`, sắp xếp `id ASC`.

### 2. Check-in lịch hẹn
- **Endpoint**: `POST /api/appointments/{id}/check-in`
- **Request body**:
  ```json
  { "arrivalTime": "HH:mm" }
  ```
- **Kiểm tra hợp lệ**:
  - Không tìm thấy `id` -> `404 Not Found` (`{"error": "Appointment not found"}`).
  - `arrivalTime` thiếu hoặc không đúng giờ đồng hồ `HH:mm` (`00:00`–`23:59`, dùng `parseClockTime`) -> `400 Bad Request`.
  - Trạng thái hiện tại khác `BOOKED` -> `409 Conflict` (`{"error": "Only BOOKED appointments can check in"}`).
  - Ngày hẹn khác `CLINICQ_TODAY` (`!appointmentDate.equals(today)`) -> `409 Conflict` (`{"error": "Check-in is only allowed on the appointment date"}`).
  - Độ trễ: cho phép đến sớm, đúng giờ, hoặc **trễ tối đa 15 phút** (`arrivalTime <= startTime + 15 phút`). Nếu trễ `> 15 phút`, áp dụng **Quy tắc tự quyết** bên dưới.
- **Kết quả thành công (`200 OK`)**:
  - Cập nhật `status = CHECKED_IN`, `arrival_time = arrivalTime`.
  - Trả về `{"appointment": ...}`.

### Quy tắc tự quyết khi check-in trễ > 15 phút
- **Câu hỏi**: Khi bệnh nhân đến check-in trễ quá 15 phút so với `start_time` (`arrivalTime > startTime.plusMinutes(15)`), hệ thống và lễ tân xử lý như thế nào?
- **Quyết định**: Từ chối check-in với mã `400 Bad Request` (`{"error": "Check-in rejected: arrival time is more than 15 minutes late"}`). Hệ thống **không** chuyển trạng thái sang `CHECKED_IN` và **không** tự động huỷ lịch.
- **Trạng thái / Phí / Bước tiếp theo của lễ tân**:
  - **Trạng thái lịch hẹn**: Giữ nguyên `BOOKED` (vì chưa `CHECKED_IN` nên cũng không thể hoàn tất khám ở mục 4.3).
  - **Phí phát sinh**: `0 VND` tại bước check-in.
  - **Bước tiếp theo của lễ tân**: Thông báo bệnh nhân đã quá thời gian ân hạn 15 phút; hướng dẫn đặt lịch khám mới vào khung giờ/ngày còn trống phù hợp (không dùng luồng đổi lịch trong ngày vì 4.2 cấm đổi vào đúng ngày hẹn).
- **Lý do**:
  1. Bảo vệ khung slot 30 phút cho bác sĩ và các bệnh nhân đến đúng giờ tiếp theo.
  2. Nhất quán với biên hợp lệ `trễ <= 15 phút` và với 4 trạng thái chuẩn (`BOOKED`, `CHECKED_IN`, `COMPLETED`, `CANCELLED`).
  3. Request lỗi `4xx` không âm thầm làm biến đổi dữ liệu DB.
- **Test case kiểm chứng**:
  - Dữ liệu: Lịch `#1` (`Nguyen Van An`, `2026-12-23`, `start_time = 08:00`, `status = BOOKED`), `CLINICQ_TODAY = 2026-12-23`.
  - Ca trễ quá 15 phút: `POST /api/appointments/1/check-in` với `{"arrivalTime": "08:16"}` -> HTTP `400`, body `{"error": "..."}`, DB vẫn giữ `status = BOOKED`, `arrival_time = NULL`.
  - Ca biên đúng 15 phút: `POST /api/appointments/1/check-in` với `{"arrivalTime": "08:15"}` -> HTTP `200`, `status = CHECKED_IN`, `arrival_time = "08:15"`.

---

## Mục 4.2: Đổi lịch và lịch sử đổi lịch

### 1. Đổi lịch hẹn
- **Endpoint**: `POST /api/appointments/{id}/reschedule`
- **Request body**:
  ```json
  {
    "newDate": "YYYY-MM-DD",
    "newStartTime": "HH:mm"
  }
  ```
- **Kiểm tra hợp lệ**:
  - Không tìm thấy `id` -> `404 Not Found`.
  - Trạng thái hiện tại khác `BOOKED` -> `409 Conflict` (`{"error": "Only BOOKED appointments can be rescheduled"}`).
  - Ngày hẹn cũ `< today` (`appointmentDate.isBefore(today)`) -> `409 Conflict` (`{"error": "Past appointments cannot be rescheduled"}`).
  - `rescheduleCount >= 2` (tối đa 2 lần đổi, lần thứ 3 bị chặn) -> `409 Conflict` (`{"error": "Maximum reschedule limit (2) reached"}`).
  - Kiểm tra ngày/giờ mới:
    - `newDate` phải hợp lệ (`parseStrictDate`) và nằm trong `(today, today + 14 ngày]` -> sai -> `400 Bad Request`.
    - `newStartTime` phải đúng slot (`parseSlotTime`: `:00` hoặc `:30`, `08:00–11:30` hoặc `13:30–16:30`) -> sai -> `400 Bad Request`.
    - Không trùng nguyên lịch cũ (`newDate.equals(oldDate) && newStartTime.equals(oldStartTime)`) -> `400 Bad Request`.
  - Kiểm tra trùng slot bác sĩ:
    - Trùng khi cùng `doctor_id`, `newDate`, `newStartTime` có lịch với `status IN (BOOKED, CHECKED_IN, COMPLETED)`.
    - **`CANCELLED` không giữ slot**: lịch đã `CANCELLED` ở khung giờ đích không gây xung đột -> cho phép đổi vào.
    - Nếu trùng -> `409 Conflict` (`{"error": "Doctor already has an appointment in this slot"}`).
- **Tính phí đổi lịch (`fee`)**:
  - `daysNotice = ChronoUnit.DAYS.between(today, oldAppointmentDate)`:
    - `daysNotice >= 3`: `0%` (`fee = 0`).
    - `1 <= daysNotice <= 2`: `15%` của `consultationFee`, làm tròn hàng nghìn (`230,000 * 15% = 34,500 -> 35,000`).
    - `daysNotice == 0` (đúng ngày hẹn): `30%` của `consultationFee`, làm tròn hàng nghìn.
- **Cập nhật khi thành công (`200 OK`)**:
  - Giữ nguyên `doctor` và `consultationFee`.
  - `appointmentDate = newDate`, `startTime = newStartTime`.
  - `rescheduleCount = rescheduleCount + 1`.
  - `rescheduleFee = rescheduleFee + fee`.
  - Lưu 1 bản ghi vào `appointment_reschedule_history` (`old_date`, `old_start_time`, `new_date`, `new_start_time`, `reschedule_fee`, `executed_date`).
  - Trả về `{"appointment": ..., "fee": fee, "history": [...]}`.

### 2. Thiết kế bảng lịch sử đổi lịch (tương thích khi chạy lại `init.sql`)
- Tên bảng: `appointment_reschedule_history` (entity `AppointmentRescheduleHistory`).
- **Chiến lược tương thích khi chạy lại `init.sql`**:
  - Vì `init.sql` thực hiện `DROP DATABASE IF EXISTS clinicq_db; CREATE DATABASE ...` và `application.properties` dùng `spring.jpa.hibernate.ddl-auto=update`, bảng mới được khai báo **đồng thời** trong JPA `@Entity` (Hibernate tự tạo lại khi backend khởi động sau `init.sql`) **và** thêm `CREATE TABLE IF NOT EXISTS appointment_reschedule_history (...)` vào `database/init.sql` (không chạm 22 row dữ liệu mẫu).
- **Cấu trúc cột**:
  - `id BIGINT AUTO_INCREMENT PRIMARY KEY`
  - `appointment_id BIGINT NOT NULL` (`FK -> appointments(id)`)
  - `old_date DATE NOT NULL`
  - `old_start_time TIME NOT NULL`
  - `new_date DATE NOT NULL`
  - `new_start_time TIME NOT NULL`
  - `reschedule_fee INT NOT NULL DEFAULT 0`
  - `executed_date DATE NOT NULL` (ghi nhận theo `CLINICQ_TODAY`)
- **Endpoint xem lịch sử**: `GET /api/appointments/{id}/reschedule-history`
  - Nếu `id` không tồn tại -> `404 Not Found`.
  - Thành công -> `200 OK`, trả về `{"history": [...]}` sắp xếp `id ASC`.

---

## Mục 4.3: Hoàn tất khám và báo cáo doanh thu

### 1. Hoàn tất khám (Complete Appointment)
- **Endpoint**: `POST /api/appointments/{id}/complete`
- **Request body**:
  ```json
  {
    "serviceFee": 120000,
    "discountCode": "HEALTH10"
  }
  ```
- **Kiểm tra hợp lệ**:
  - Không tìm thấy `id` -> `404 Not Found`.
  - Trạng thái hiện tại khác `CHECKED_IN` (VD: `BOOKED`, `COMPLETED`, `CANCELLED`) -> `409 Conflict` (`{"error": "Only CHECKED_IN appointments can be completed"}`).
  - `serviceFee`: tuỳ chọn (mặc định `0` nếu bỏ trống/`null`), phải là số nguyên `>= 0` (sai kiểu, số thập phân hoặc `< 0` -> `400 Bad Request`).
  - `discountCode`: tuỳ chọn.
    - `null` hoặc chuỗi rỗng `""` -> không áp mã (`discountCode = null`, `discountAmount = 0`).
    - Nếu có truyền giá trị khác rỗng: chỉ khớp chính xác `"HEALTH10"` (không trim, phân biệt hoa/thường). Bất kỳ giá trị nào khác -> `400 Bad Request` (`{"error": "Invalid discount code"}`).
- **Công thức tính tiền**:
  - `discountBase = consultationFee + serviceFee` (**`HEALTH10` không tính trên `reschedule_fee`**).
  - Nếu `discountCode` là `"HEALTH10"`:
    - `rawDiscount = roundToThousand(discountBase * 10%)`.
    - `discountAmount = Math.min(rawDiscount, 50000)` (trần tối đa `50,000 VND`).
  - Ngược lại: `discountAmount = 0`.
  - `totalAmount = consultationFee + rescheduleFee + serviceFee - discountAmount`.
  - Kiểm chứng với `init.sql`:
    - Row `#14`: `(185,000 + 120,000) * 10% = 30,500 -> 31,000`; `total = 305,000 - 31,000 = 274,000`.
    - Row `#16`: `(230,000 + 400,000) * 10% = 63,000 -> trần 50,000`; `total = 630,000 - 50,000 = 580,000`.
    - Row `#17`: `consultation 320,000 + reschedule 48,000 = 368,000`.
- **Cập nhật khi thành công (`200 OK`)**:
  - `status = COMPLETED`, `serviceFee`, `discountCode`, `discountAmount`, `totalAmount`, `completedDate = getToday()`.
  - Sau khi `COMPLETED`, mọi yêu cầu check-in hoặc đổi lịch tiếp theo trả `409 Conflict`.
  - Trả về `{"appointment": ...}`.

### 2. Báo cáo doanh thu theo bác sĩ trong khoảng ngày
- **Endpoint**: `GET /api/reports/revenue?from=YYYY-MM-DD&to=YYYY-MM-DD`
- **Kiểm tra hợp lệ**:
  - `from` và `to` bắt buộc có mặt và đúng định dạng `YYYY-MM-DD` (`parseStrictDate`) -> thiếu hoặc sai -> `400 Bad Request`.
  - `from.isAfter(to)` -> `400 Bad Request` (`{"error": "from date must not be after to date"}`).
- **Nghiệp vụ**:
  - Trả đủ **tất cả bác sĩ** sắp xếp theo `id` tăng dần (không xếp hạng theo doanh thu).
  - Với mỗi bác sĩ:
    - `completedCount`: số lịch `COMPLETED` có `completedDate` nằm trong `[from, to]`.
    - `cancelledCount`: số lịch `CANCELLED` có `appointmentDate` nằm trong `[from, to]`.
    - `totalRevenue`: tổng `totalAmount` của các lịch `COMPLETED` trong `[from, to]`.
    - Bỏ qua `BOOKED` và `CHECKED_IN`.
  - Trả `200 OK` gồm: `from`, `to`, `completedCount`, `cancelledCount`, `totalRevenue`, `doctors` (`[{ doctorId, doctorName, specialty, completedCount, cancelledCount, totalRevenue }]`).

---

## Tổng hợp Edge Cases & HTTP Status
| Tình huống | HTTP Status |
|---|---|
| `patient` có dấu cách / chữ thường, `specialty` hợp lệ | `200` |
| `status` / `specialty` / `discountCode` / `serviceFee < 0` / ngày giờ sai format / lịch quá khứ / đổi đúng ngày hẹn / check-in trễ > 15 phút / `from > to` | `400` |
| `doctorId` hoặc `appointmentId` không tồn tại | `404` |
| Sai chuyển trạng thái (check-in hoặc đổi lịch khi không phải `BOOKED`, hoàn tất khi không phải `CHECKED_IN`), check-in khác ngày hẹn, vượt quá 2 lần đổi lịch, trùng khung giờ bác sĩ (trừ `CANCELLED`) | `409` |

## Phạm vi không làm (Out-of-Scope)
- API/UI huỷ lịch (`CANCELLED`), thêm/sửa/xoá bác sĩ, quản lý bệnh nhân riêng.
- Đăng nhập, phân quyền người dùng, thanh toán trực tuyến hoặc xuất hoá đơn PDF.
- Đổi bác sĩ khi đổi lịch (đổi lịch giữ nguyên bác sĩ ban đầu).
- Thay đổi cấu hình khung giờ slot hoặc phân trang danh sách.

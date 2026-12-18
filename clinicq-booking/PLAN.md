# PLAN.md

Kế hoạch triển khai theo từng bước nhỏ cho mục 4.1, 4.2, 4.3, UI và kiểm thử/build.

---

## Bước 1: Hạ tầng chung (Rounding helper & Lịch sử DB)
- **File chạm tới**:
  - `clinicq-booking/database/init.sql` (thêm `CREATE TABLE IF NOT EXISTS appointment_reschedule_history ...` tương thích chạy lại `init.sql`)
  - `clinicq-booking/backend/src/main/java/com/clinicq/model/AppointmentRescheduleHistory.java` (mới)
  - `clinicq-booking/backend/src/main/java/com/clinicq/repository/AppointmentRescheduleHistoryRepository.java` (mới)
  - `clinicq-booking/backend/src/main/java/com/clinicq/service/AppointmentService.java` (thêm helper `roundToThousand(long)`)
- **Kiểm chứng**:
  - Chạy lại `database/init.sql` vào MySQL để xác nhận bảng `doctors`, `appointments` (22 row) và `appointment_reschedule_history` tạo sạch không lỗi.
  - Compile backend: `cd clinicq-booking/backend; .\gradlew.bat compileJava` -> `BUILD SUCCESSFUL`.

## Bước 2: Mục 4.1 — Tìm kiếm, lọc chuyên khoa và Check-in
- **File chạm tới**:
  - `clinicq-booking/backend/src/main/java/com/clinicq/dto/CheckInRequest.java` (mới)
  - `clinicq-booking/backend/src/main/java/com/clinicq/service/AppointmentService.java` (sửa `listAppointments` hỗ trợ `patient` trim + case-insensitive và `specialty`; thêm `checkInAppointment`)
  - `clinicq-booking/backend/src/main/java/com/clinicq/controller/AppointmentController.java` (thêm `@RequestParam(required = false) String specialty`, endpoint `POST /api/appointments/{id}/check-in`)
- **Kiểm chứng**:
  - Khởi động backend từ `clinicq-booking/backend/`: `.\gradlew.bat bootRun` (kiểm tra `GET /api/health` trả `today: "2026-12-23"`).
  - Kiểm thử API bằng `curl.exe`:
    - `curl.exe -s "http://localhost:8080/api/appointments?patient=%20nguyen%20"` -> tìm thấy `Nguyen Van An`, `Nguyen Thu Ha`, `Nguyen Duc Long`.
    - `curl.exe -s "http://localhost:8080/api/appointments?specialty=INVALID"` -> HTTP `400`, `{"error":"Invalid specialty filter"}`.
    - `POST /api/appointments/10/check-in` (`2026-12-20`) -> HTTP `400` (khác ngày hẹn).
    - `POST /api/appointments/1/check-in` với `{"arrivalTime":"08:16"}` -> HTTP `400` (trễ > 15 phút, status giữ `BOOKED`).
    - `POST /api/appointments/1/check-in` với `{"arrivalTime":"08:15"}` -> HTTP `200`, `status: "CHECKED_IN"`.
    - `POST /api/appointments/999/check-in` -> HTTP `404`.

## Bước 3: Mục 4.2 — Đổi lịch và lịch sử đổi lịch
- **File chạm tới**:
  - `clinicq-booking/backend/src/main/java/com/clinicq/dto/RescheduleAppointmentRequest.java` (mới)
  - `clinicq-booking/backend/src/main/java/com/clinicq/service/AppointmentService.java` (thêm `rescheduleAppointment` với `@Transactional`, tính phí 0%/15% làm tròn nghìn, lưu `AppointmentRescheduleHistory`, thêm `getRescheduleHistory`)
  - `clinicq-booking/backend/src/main/java/com/clinicq/controller/AppointmentController.java` (thêm `POST /api/appointments/{id}/reschedule` và `GET /api/appointments/{id}/reschedule-history`)
- **Kiểm chứng**:
  - Chạy lại `init.sql` để reset dữ liệu gốc trước khi test các ca:
    - Ca `>= 3 ngày`: `#5` (`2026-12-26`) đổi sang `2026-12-29 10:00` -> `200`, `rescheduleFee = 0`.
    - Ca `1–2 ngày` có làm tròn: `#4` (`2026-12-24`, phí `230,000`) -> `200`, `rescheduleFee = 35000`.
    - Ca đúng ngày hẹn: `#12` (`2026-12-23`) -> `400`.
    - Ca lịch đã qua: `#10` (`2026-12-20`) -> `400`.
    - Ca đổi lần 3: `#8` (`rescheduleCount = 2`) -> `409`.
    - Ca trùng slot đang giữ vs slot của lịch `CANCELLED` (`#7`, bác sĩ 5, `2026-12-27 14:00`): đổi `#6` (bác sĩ 5) sang `2026-12-27 14:00` -> `200`.
    - Xem lịch sử: `GET /api/appointments/4/reschedule-history` -> `200`, trả đúng bản ghi vừa đổi.

## Bước 4: Mục 4.3 — Hoàn tất khám và báo cáo doanh thu
- **File chạm tới**:
  - `clinicq-booking/backend/src/main/java/com/clinicq/dto/CompleteAppointmentRequest.java` (mới)
  - `clinicq-booking/backend/src/main/java/com/clinicq/dto/RevenueReportResponse.java` (mới)
  - `clinicq-booking/backend/src/main/java/com/clinicq/controller/ReportController.java` (mới, `@RequestMapping("/api/reports")`)
  - `clinicq-booking/backend/src/main/java/com/clinicq/service/AppointmentService.java` (thêm `completeAppointment`, `getRevenueReport`)
  - `clinicq-booking/backend/src/main/java/com/clinicq/controller/AppointmentController.java` (thêm `POST /api/appointments/{id}/complete`)
- **Kiểm chứng**:
  - Hoàn tất không mã (`#3`, `serviceFee: 0`): `totalAmount = 200000`, `completedDate = "2026-12-23"`.
  - Mã `HEALTH10` dưới trần (`#9`, `consultationFee: 185000`, `serviceFee: 120000`): `discountAmount = 31000`, `totalAmount = 274000`.
  - Mã `HEALTH10` chạm trần (`serviceFee: 400000` + `consultationFee >= 100000`): `discountAmount = 50000`.
  - Không giảm trên `rescheduleFee`: lịch có `rescheduleFee > 0` + `HEALTH10` -> kiểm tra `discountAmount` chỉ tính trên `consultationFee + serviceFee`, và `totalAmount` cộng đầy đủ `rescheduleFee`.
  - Phí dịch vụ âm (`serviceFee: -1000`) -> `400`; mã giảm giá sai -> `400`; hoàn tất lịch `BOOKED` (`#2`) -> `409`.
  - Báo cáo: `GET /api/reports/revenue?from=2026-12-10&to=2026-12-18` -> `completedCount = 4`, `totalRevenue = 1472000`; `from > to` hoặc sai định dạng -> `400`.

## Bước 5: Frontend UI (`frontend/`)
- **File chạm tới**:
  - `clinicq-booking/frontend/src/api/appointmentsApi.js` (thêm `specialty` param trong `fetchAppointments`, thêm `checkInAppointment`, `rescheduleAppointment`, `fetchRescheduleHistory`, `completeAppointment`, `fetchRevenueReport`)
  - `clinicq-booking/frontend/src/App.jsx` (thêm dropdown lọc chuyên khoa, các nút thao tác theo trạng thái: `Check-in`, `Đổi lịch`, `Lịch sử`, `Hoàn tất`, modal/form nhập dữ liệu tương ứng và card Báo cáo doanh thu theo khoảng ngày)
  - `clinicq-booking/frontend/src/styles.css` (bổ sung style gọn cho action buttons, modal/inline panel và bảng báo cáo nếu cần)
- **Kiểm chứng**:
  - Khởi động frontend: `cd clinicq-booking/frontend; npm run dev` -> truy cập `http://localhost:5173`.
  - Thao tác thực tế trên trình duyệt cho luồng 4.1 (lọc tên/chuyên khoa, check-in), 4.2 (đổi lịch, xem lịch sử), 4.3 (hoàn tất khám có/không `HEALTH10`, xem báo cáo doanh thu) và kiểm tra banner hiển thị đúng thông báo lỗi `error` từ backend.

## Bước 6: Automated Tests & Build cuối
- **File chạm tới**:
  - `clinicq-booking/backend/src/test/java/com/clinicq/service/AppointmentServiceTest.java` (mới — unit/integration test cho rounding VND, 4.1, 4.2, 4.3 và edge cases)
- **Kiểm chứng**:
  - Backend test: `cd clinicq-booking/backend; .\gradlew.bat test` -> toàn bộ test pass.
  - Frontend build: `cd clinicq-booking/frontend; npm run build` -> build `dist/` thành công không lỗi.
  - Kiểm tra sạch phạm vi: `git status` / `git diff --stat` không chạm `.env`, `node_modules`, `build`, `dist`.

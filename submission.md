# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 07
- **Họ và tên:** Nguyến Hoàng Phúc
- **Lớp:** CNTT1
- **Link repository GitHub:** https://github.com/acsu345/HN_KS24_CNTT1_AIDD_Hackathon01_NguyenHoangPhuc_07
- **Hệ điều hành:** (Windows / macOS)
- **Phiên bản Java, Node.js:**

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp bệnh nhân đến trễ quá 15 phút (mục 4.3):

```text
clinicq-booking/AGENT_RULES.md — quy ước dự án.
clinicq-booking/SPEC.md — đặc tả mục 4.1, phần “Quy tắc tự quyết khi check-in trễ > 15 phút”.
clinicq-booking/PLAN.md — kế hoạch triển khai và kiểm chứng mục 4.1–4.3.

Quyết định khi bệnh nhân đến trễ quá 15 phút: từ chối check-in với HTTP 400; giữ lịch ở trạng thái BOOKED, không phát sinh phí và không tự động huỷ. Lễ tân thông báo bệnh nhân đã quá thời gian ân hạn và hướng dẫn đặt lịch khám mới.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên, lọc chuyên khoa, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `nguyen`, tìm có dấu cách, chuyên khoa sai, check-in trễ đúng 15 phút, check-in khác ngày hẹn, giờ đến sai, lịch không tồn tại).

```shell
GET http://localhost:8080/api/health
```

```text
"ok":true,"today":"2026-12-23"
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Đổi lịch và lịch sử)

Ghi các ca: báo trước từ 3 ngày, báo trước 1–2 ngày (có làm tròn), đổi đúng ngày hẹn, trùng khung giờ bác sĩ, đổi vào khung giờ của lịch đã huỷ, đổi lần 3, ngày hoặc giờ mới sai, lịch đã qua, xem lịch sử.

```shell
curl.exe -i -X POST http://localhost:8080/api/appointments/5/reschedule -H "Content-Type: application/json" -d '{\"newDate\":\"2027-01-06\",\"newStartTime\":\"10:00\"}'              
```

```text
Vary: Origin
Vary: Access-Control-Request-Method
Vary: Access-Control-Request-Headers
Content-Type: application/json
Transfer-Encoding: chunked
Date: Fri, 18 Dec 2026 02:16:37 GMT

{"appointment":{"id":5,"doctor":{"id":4,"name":"Pham Thu Trang","specialty":"PEDIATRICS","consultationFee":230000},"patientName":"Do Thanh Tam","appointmentDate":"2027-01-06","startTime":"10:00","consultationFee":230000,"status":"BOOKED","rescheduleCount":1,"rescheduleFee":0,"arrivalTime":null,"serviceFee":0,"discountCode":null,"discountAmount":0,"totalAmount":0,"completedDate":null},"fee":0,"history":[{"id":1,"appointmentId":5,"oldDate":"2026-12-26","oldStartTime":"10:00","newDate":"2027-01-06","newStartTime":"10:00","rescheduleFee":0,"executedDate":"2026-12-23"}]}
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Hoàn tất khám và báo cáo)

Ghi các ca: hoàn tất không mã, mã giảm dưới trần, mã chạm trần, phí dịch vụ sai, mã sai, hoàn tất lịch chưa check-in, bệnh nhân đến trễ quá 15 phút (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
curl.exe -i -X POST http://localhost:8080/api/appointments/3/complete -H "Content-Type: application/json" -d '{}'
```

```text
Vary: Origin
Vary: Access-Control-Request-Method
Vary: Access-Control-Request-Headers
Content-Type: application/json
Transfer-Encoding: chunked
Date: Fri, 18 Dec 2026 02:11:25 GMT

{"appointment":{"id":3,"doctor":{"id":3,"name":"Le Minh Tuan","specialty":"PEDIATRICS","consultationFee":200000},"patientName":"Le Hoang Nam","appointmentDate":"2026-12-23","startTime":"08:30","consultationFee":200000,"status":"COMPLETED","rescheduleCount":0,"rescheduleFee":0,"arrivalTime":"08:20","serviceFee":0,"discountCode":null,"discountAmount":0,"totalAmount":200000,"completedDate":"2026-12-23"}}
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | | | |
| 2 | | | |
| 3 | | | |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.


```text
git log --oneline:
61c1e56 (HEAD -> main, origin/main) complete appointments, discount and doctor report
1e510c7 Update UI, date
5d765c0 hackathon01

git diff --stat <commit đầu> HEAD
  .idea/.gitignore                                   |  10 +
 .idea/dataSources.xml                              |  17 +
 .idea/data_source_mapping.xml                      |   6 +
 .idea/misc.xml                                     |   6 +
 .idea/modules.xml                                  |   8 +
 .idea/starter-kit.iml                              |   9 +
 .idea/vcs.xml                                      |   6 +
 clinicq-booking/SPEC.md                            |  58 +--
 clinicq-booking/backend/build.gradle               |   3 +-
 .../gradle/wrapper/gradle-wrapper.properties       |   5 +-
 .../clinicq/controller/AppointmentController.java  |  38 +-
 .../com/clinicq/controller/ReportController.java   |  25 +
 .../main/java/com/clinicq/dto/CheckInRequest.java  |  13 +
 .../clinicq/dto/CompleteAppointmentRequest.java    |  22 +
 .../java/com/clinicq/dto/DoctorRevenueSummary.java |  51 +++
 .../clinicq/dto/RescheduleAppointmentRequest.java  |  22 +
 .../clinicq/dto/RescheduleAppointmentResponse.java |  30 ++
 .../com/clinicq/dto/RevenueReportResponse.java     |  51 +++
 .../clinicq/exception/GlobalExceptionHandler.java  |   6 +
 .../model/AppointmentRescheduleHistory.java        | 111 +++++
 .../AppointmentRescheduleHistoryRepository.java    |  10 +
 .../com/clinicq/service/AppointmentService.java    | 287 +++++++++++-
 .../src/main/resources/application.properties      |   2 +-
 .../controller/AppointmentControllerTest.java      | 199 ++++++++
 .../clinicq/controller/ReportControllerTest.java   |  54 +++
 .../clinicq/service/AppointmentServiceTest.java    | 506 +++++++++++++++++++++
 clinicq-booking/database/init.sql                  |  12 +
 clinicq-booking/frontend/package-lock.json         |   4 +
 clinicq-booking/frontend/src/App.jsx               | 398 +++++++++++++++-
 .../frontend/src/api/appointmentsApi.js            |  45 +-
 clinicq-booking/frontend/src/styles.css            |   7 +
 submission.md                                      |  45 +-
 32 files changed, 2013 insertions(+), 53 deletions(-)

git status:
Your branch is up to date with 'origin/main'.

Changes not staged for commit:
  (use "git add <file>..." to update what will be committed)
  (use "git restore <file>..." to discard changes in working directory)
        modified:   submission.md

no changes added to commit (use "git add" and/or "git commit -a")

npm run build:
sau khi chạy lệnh `npm run build` trong thư mục `frontend/`, không có lỗi nào xảy ra, các tệp được build ra thư mục `frontend/dist/` như mong đợi.
```

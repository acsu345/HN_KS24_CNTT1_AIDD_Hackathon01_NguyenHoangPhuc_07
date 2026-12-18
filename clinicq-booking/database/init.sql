-- Reset the whole database (also removes tables you created yourself), then reload sample data.
-- Stop the backend before running this file, start it again afterwards.
DROP DATABASE IF EXISTS clinicq_db;
CREATE DATABASE clinicq_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE clinicq_db;

CREATE TABLE doctors (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  specialty VARCHAR(20) NOT NULL,
  consultation_fee INT NOT NULL
);

CREATE TABLE appointments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  doctor_id BIGINT NOT NULL,
  patient_name VARCHAR(100) NOT NULL,
  appointment_date DATE NOT NULL,
  start_time TIME NOT NULL,
  consultation_fee INT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'BOOKED',
  reschedule_count INT NOT NULL DEFAULT 0,
  reschedule_fee INT NOT NULL DEFAULT 0,
  arrival_time TIME NULL,
  service_fee INT NOT NULL DEFAULT 0,
  discount_code VARCHAR(20) NULL,
  discount_amount INT NOT NULL DEFAULT 0,
  total_amount INT NOT NULL DEFAULT 0,
  completed_date DATE NULL,
  CONSTRAINT fk_appointments_doctor FOREIGN KEY (doctor_id) REFERENCES doctors(id)
);

CREATE TABLE IF NOT EXISTS appointment_reschedule_history (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  appointment_id BIGINT NOT NULL,
  old_date DATE NOT NULL,
  old_start_time TIME NOT NULL,
  new_date DATE NOT NULL,
  new_start_time TIME NOT NULL,
  reschedule_fee INT NOT NULL DEFAULT 0,
  executed_date DATE NOT NULL,
  CONSTRAINT fk_reschedule_history_appointment FOREIGN KEY (appointment_id) REFERENCES appointments(id)
);

-- Default system date (CLINICQ_TODAY): 2026-12-23

INSERT INTO doctors (id, name, specialty, consultation_fee) VALUES
  (1, 'Nguyen Thi Lan', 'GENERAL', 150000),
  (2, 'Tran Van Hung', 'GENERAL', 185000),
  (3, 'Le Minh Tuan', 'PEDIATRICS', 200000),
  (4, 'Pham Thu Trang', 'PEDIATRICS', 230000),
  (5, 'Hoang Duc Minh', 'DERMATOLOGY', 250000),
  (6, 'Vo Ngoc Anh', 'DERMATOLOGY', 320000);

INSERT INTO appointments (id, doctor_id, patient_name, appointment_date, start_time, consultation_fee, status, reschedule_count, reschedule_fee, arrival_time, service_fee, discount_code, discount_amount, total_amount, completed_date) VALUES
  ( 1, 1, 'Nguyen Van An', '2026-12-23', '08:00', 150000, 'BOOKED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  ( 2, 2, 'Tran Thi Bich', '2026-12-23', '09:00', 185000, 'BOOKED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  ( 3, 3, 'Le Hoang Nam', '2026-12-23', '08:30', 200000, 'CHECKED_IN', 0, 0, '08:20', 0, NULL, 0, 0, NULL),
  ( 4, 4, 'Pham Minh Chau', '2026-12-24', '09:00', 230000, 'BOOKED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  ( 5, 4, 'Do Thanh Tam', '2026-12-26', '10:00', 230000, 'BOOKED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  ( 6, 5, 'Vu Ngoc Mai', '2026-12-25', '14:00', 250000, 'BOOKED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  ( 7, 5, 'Bui Quang Huy', '2026-12-27', '14:00', 250000, 'CANCELLED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  ( 8, 6, 'Nguyen Thu Ha', '2026-12-28', '15:00', 320000, 'BOOKED', 2, 48000, NULL, 0, NULL, 0, 0, NULL),
  ( 9, 2, 'Hoang Gia Bao', '2026-12-23', '13:30', 185000, 'CHECKED_IN', 0, 0, '13:25', 0, NULL, 0, 0, NULL),
  (10, 1, 'Dang Thu Thao', '2026-12-20', '09:00', 150000, 'BOOKED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  (11, 3, 'Ngo Minh Khoa', '2026-12-29', '08:00', 200000, 'BOOKED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  (12, 1, 'Ly Thanh Tung', '2026-12-23', '10:30', 150000, 'BOOKED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  (13, 5, 'Phan Thi Hoa', '2026-12-10', '09:00', 250000, 'COMPLETED', 0, 0, '08:50', 0, NULL, 0, 250000, '2026-12-10'),
  (14, 2, 'Trinh Van Duc', '2026-12-12', '10:00', 185000, 'COMPLETED', 0, 0, '09:55', 120000, 'HEALTH10', 31000, 274000, '2026-12-12'),
  (15, 3, 'Mai Anh Thu', '2026-12-15', '08:30', 200000, 'CANCELLED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  (16, 4, 'Cao Bao Ngoc', '2026-12-16', '14:30', 230000, 'COMPLETED', 0, 0, '14:30', 400000, 'HEALTH10', 50000, 580000, '2026-12-16'),
  (17, 6, 'Kieu Minh Duc', '2026-12-18', '15:30', 320000, 'COMPLETED', 1, 48000, '15:20', 0, NULL, 0, 368000, '2026-12-18'),
  (18, 1, 'Ta Thi Nhung', '2026-12-19', '08:00', 150000, 'CANCELLED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  (19, 3, 'Nguyen Duc Long', '2026-12-22', '09:30', 200000, 'COMPLETED', 0, 0, '09:20', 50000, NULL, 0, 250000, '2026-12-22'),
  (20, 6, 'Lam Gia Han', '2026-12-23', '16:00', 320000, 'BOOKED', 0, 0, NULL, 0, NULL, 0, 0, NULL),
  (21, 4, 'Tran Quoc Viet', '2026-12-30', '13:30', 230000, 'BOOKED', 1, 35000, NULL, 0, NULL, 0, 0, NULL),
  (22, 2, 'Duong My Linh', '2026-12-05', '11:00', 185000, 'COMPLETED', 0, 0, '10:50', 0, NULL, 0, 185000, '2026-12-05');

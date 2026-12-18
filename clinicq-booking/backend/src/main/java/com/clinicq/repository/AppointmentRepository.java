package com.clinicq.repository;

import com.clinicq.model.Appointment;
import com.clinicq.model.AppointmentStatus;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
  List<Appointment> findAllByOrderByIdAsc();

  List<Appointment> findByDoctorIdAndAppointmentDateAndStartTimeAndStatusIn(
      Long doctorId, LocalDate appointmentDate, LocalTime startTime, List<AppointmentStatus> statuses);
}

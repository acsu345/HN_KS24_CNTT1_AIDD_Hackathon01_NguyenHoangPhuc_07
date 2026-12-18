package com.clinicq.repository;

import com.clinicq.model.AppointmentRescheduleHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppointmentRescheduleHistoryRepository
    extends JpaRepository<AppointmentRescheduleHistory, Long> {
  List<AppointmentRescheduleHistory> findByAppointmentIdOrderByIdAsc(Long appointmentId);
}

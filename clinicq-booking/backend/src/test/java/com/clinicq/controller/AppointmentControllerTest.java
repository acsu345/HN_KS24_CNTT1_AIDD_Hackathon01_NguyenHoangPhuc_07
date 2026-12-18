package com.clinicq.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.clinicq.dto.RescheduleAppointmentResponse;
import com.clinicq.exception.ApiException;
import com.clinicq.model.Appointment;
import com.clinicq.model.AppointmentRescheduleHistory;
import com.clinicq.model.AppointmentStatus;
import com.clinicq.model.Doctor;
import com.clinicq.model.Specialty;
import com.clinicq.service.AppointmentService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AppointmentController.class)
class AppointmentControllerTest {
  @Autowired
  private MockMvc mockMvc;

  @MockBean
  private AppointmentService appointmentService;

  @Test
  void listAppointments_forwardsAllFilters() throws Exception {
    Doctor doc = new Doctor();
    doc.setId(1L);
    doc.setName("Nguyen Thi Lan");
    doc.setSpecialty(Specialty.GENERAL);
    doc.setConsultationFee(150000);

    Appointment appt = new Appointment();
    appt.setId(1L);
    appt.setDoctor(doc);
    appt.setPatientName("Nguyen Van An");
    appt.setAppointmentDate(LocalDate.of(2026, 12, 23));
    appt.setStartTime(LocalTime.of(8, 0));
    appt.setConsultationFee(150000);
    appt.setStatus(AppointmentStatus.BOOKED);

    when(appointmentService.listAppointments("BOOKED", "  nguyen ", "GENERAL"))
        .thenReturn(List.of(appt));

    mockMvc.perform(get("/api/appointments")
            .param("status", "BOOKED")
            .param("patient", "  nguyen ")
            .param("specialty", "GENERAL"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.appointments[0].id").value(1))
        .andExpect(jsonPath("$.appointments[0].doctor.specialty").value("GENERAL"));
  }

  @Test
  void checkIn_returns200AndApiErrorJsonOn400_404_409() throws Exception {
    Doctor doc = new Doctor();
    doc.setId(1L);
    doc.setName("Nguyen Thi Lan");
    doc.setSpecialty(Specialty.GENERAL);
    doc.setConsultationFee(150000);

    Appointment checkedIn = new Appointment();
    checkedIn.setId(1L);
    checkedIn.setDoctor(doc);
    checkedIn.setPatientName("Nguyen Van An");
    checkedIn.setAppointmentDate(LocalDate.of(2026, 12, 23));
    checkedIn.setStartTime(LocalTime.of(8, 0));
    checkedIn.setArrivalTime(LocalTime.of(8, 15));
    checkedIn.setConsultationFee(150000);
    checkedIn.setStatus(AppointmentStatus.CHECKED_IN);

    when(appointmentService.checkInAppointment(eq(1L), any())).thenReturn(checkedIn);
    when(appointmentService.checkInAppointment(eq(999L), any()))
        .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));
    when(appointmentService.checkInAppointment(eq(4L), any()))
        .thenThrow(new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed on the appointment date"));
    when(appointmentService.checkInAppointment(eq(12L), any()))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "arrivalTime must be a valid HH:mm time"));

    mockMvc.perform(post("/api/appointments/1/check-in")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"arrivalTime\":\"08:15\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.appointment.status").value("CHECKED_IN"))
        .andExpect(jsonPath("$.appointment.arrivalTime").value("08:15"));

    mockMvc.perform(post("/api/appointments/999/check-in")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"arrivalTime\":\"08:00\"}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Appointment not found"));

    mockMvc.perform(post("/api/appointments/4/check-in")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"arrivalTime\":\"09:00\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("Check-in is only allowed on the appointment date"));

    mockMvc.perform(post("/api/appointments/12/check-in")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"arrivalTime\":\"bad\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("arrivalTime must be a valid HH:mm time"));
  }

  @Test
  void rescheduleAndHistory_returnExpectedPayloads() throws Exception {
    Doctor doc = new Doctor();
    doc.setId(4L);
    doc.setName("Pham Thu Trang");
    doc.setSpecialty(Specialty.PEDIATRICS);
    doc.setConsultationFee(230000);

    Appointment updated = new Appointment();
    updated.setId(4L);
    updated.setDoctor(doc);
    updated.setPatientName("Pham Minh Chau");
    updated.setAppointmentDate(LocalDate.of(2026, 12, 27));
    updated.setStartTime(LocalTime.of(14, 0));
    updated.setConsultationFee(230000);
    updated.setStatus(AppointmentStatus.BOOKED);
    updated.setRescheduleCount(1);
    updated.setRescheduleFee(35000);

    AppointmentRescheduleHistory entry = new AppointmentRescheduleHistory();
    entry.setId(1L);
    entry.setAppointment(updated);
    entry.setOldDate(LocalDate.of(2026, 12, 24));
    entry.setOldStartTime(LocalTime.of(9, 0));
    entry.setNewDate(LocalDate.of(2026, 12, 27));
    entry.setNewStartTime(LocalTime.of(14, 0));
    entry.setRescheduleFee(35000);
    entry.setExecutedDate(LocalDate.of(2026, 12, 23));

    when(appointmentService.rescheduleAppointment(eq(4L), any()))
        .thenReturn(new RescheduleAppointmentResponse(updated, 35000, List.of(entry)));
    when(appointmentService.getRescheduleHistory(4L)).thenReturn(List.of(entry));

    mockMvc.perform(post("/api/appointments/4/reschedule")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"newDate\":\"2026-12-27\",\"newStartTime\":\"14:00\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee").value(35000))
        .andExpect(jsonPath("$.appointment.rescheduleCount").value(1))
        .andExpect(jsonPath("$.history[0].oldStartTime").value("09:00"))
        .andExpect(jsonPath("$.history[0].newStartTime").value("14:00"));

    mockMvc.perform(get("/api/appointments/4/reschedule-history"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.history[0].rescheduleFee").value(35000));
  }

  @Test
  void completeAppointment_returnsCompletedPayload() throws Exception {
    Doctor doc = new Doctor();
    doc.setId(2L);
    doc.setName("Tran Van Hung");
    doc.setSpecialty(Specialty.GENERAL);
    doc.setConsultationFee(185000);

    Appointment completed = new Appointment();
    completed.setId(9L);
    completed.setDoctor(doc);
    completed.setPatientName("Hoang Gia Bao");
    completed.setAppointmentDate(LocalDate.of(2026, 12, 23));
    completed.setStartTime(LocalTime.of(13, 30));
    completed.setArrivalTime(LocalTime.of(13, 25));
    completed.setConsultationFee(185000);
    completed.setServiceFee(120000);
    completed.setDiscountCode("HEALTH10");
    completed.setDiscountAmount(31000);
    completed.setTotalAmount(274000);
    completed.setCompletedDate(LocalDate.of(2026, 12, 23));
    completed.setStatus(AppointmentStatus.COMPLETED);

    when(appointmentService.completeAppointment(eq(9L), any())).thenReturn(completed);

    mockMvc.perform(post("/api/appointments/9/complete")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"serviceFee\":120000,\"discountCode\":\"HEALTH10\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.appointment.status").value("COMPLETED"))
        .andExpect(jsonPath("$.appointment.discountAmount").value(31000))
        .andExpect(jsonPath("$.appointment.totalAmount").value(274000));
  }
}

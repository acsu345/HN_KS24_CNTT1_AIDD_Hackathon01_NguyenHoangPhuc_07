package com.clinicq.controller;

import com.clinicq.dto.CheckInRequest;
import com.clinicq.dto.CompleteAppointmentRequest;
import com.clinicq.dto.CreateAppointmentRequest;
import com.clinicq.dto.RescheduleAppointmentRequest;
import com.clinicq.dto.RescheduleAppointmentResponse;
import com.clinicq.model.Appointment;
import com.clinicq.model.AppointmentRescheduleHistory;
import com.clinicq.service.AppointmentService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {
  private final AppointmentService appointmentService;

  public AppointmentController(AppointmentService appointmentService) {
    this.appointmentService = appointmentService;
  }

  @GetMapping
  public Map<String, List<Appointment>> listAppointments(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String patient,
      @RequestParam(required = false) String specialty) {
    return Map.of("appointments", appointmentService.listAppointments(status, patient, specialty));
  }

  @PostMapping
  public ResponseEntity<Map<String, Appointment>> createAppointment(@RequestBody CreateAppointmentRequest request) {
    Appointment created = appointmentService.createAppointment(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("appointment", created));
  }

  @PostMapping("/{id}/check-in")
  public Map<String, Appointment> checkInAppointment(
      @PathVariable Long id,
      @RequestBody(required = false) CheckInRequest request) {
    Appointment updated = appointmentService.checkInAppointment(id, request);
    return Map.of("appointment", updated);
  }

  @PostMapping("/{id}/reschedule")
  public RescheduleAppointmentResponse rescheduleAppointment(
      @PathVariable Long id,
      @RequestBody(required = false) RescheduleAppointmentRequest request) {
    return appointmentService.rescheduleAppointment(id, request);
  }

  @GetMapping("/{id}/reschedule-history")
  public Map<String, List<AppointmentRescheduleHistory>> getRescheduleHistory(@PathVariable Long id) {
    return Map.of("history", appointmentService.getRescheduleHistory(id));
  }

  @PostMapping("/{id}/complete")
  public Map<String, Appointment> completeAppointment(
      @PathVariable Long id,
      @RequestBody(required = false) CompleteAppointmentRequest request) {
    Appointment completed = appointmentService.completeAppointment(id, request);
    return Map.of("appointment", completed);
  }
}

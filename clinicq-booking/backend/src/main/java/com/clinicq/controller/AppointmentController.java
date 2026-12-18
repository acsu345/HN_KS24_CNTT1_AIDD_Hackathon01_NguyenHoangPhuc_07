package com.clinicq.controller;

import com.clinicq.dto.CreateAppointmentRequest;
import com.clinicq.model.Appointment;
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
      @RequestParam(required = false) String patient) {
    return Map.of("appointments", appointmentService.listAppointments(status, patient));
  }

  @PostMapping
  public ResponseEntity<Map<String, Appointment>> createAppointment(@RequestBody CreateAppointmentRequest request) {
    Appointment created = appointmentService.createAppointment(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("appointment", created));
  }
}

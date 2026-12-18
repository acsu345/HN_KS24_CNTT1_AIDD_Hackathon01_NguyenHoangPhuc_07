package com.clinicq.controller;

import com.clinicq.model.Doctor;
import com.clinicq.service.AppointmentService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/doctors")
public class DoctorController {
  private final AppointmentService appointmentService;

  public DoctorController(AppointmentService appointmentService) {
    this.appointmentService = appointmentService;
  }

  @GetMapping
  public Map<String, List<Doctor>> listDoctors() {
    return Map.of("doctors", appointmentService.listDoctors());
  }
}

package com.clinicq.controller;

import com.clinicq.service.AppointmentService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {
  private final AppointmentService appointmentService;

  public HealthController(AppointmentService appointmentService) {
    this.appointmentService = appointmentService;
  }

  @GetMapping("/health")
  public Map<String, Object> health() {
    return Map.of("ok", true, "today", appointmentService.getToday().toString());
  }
}

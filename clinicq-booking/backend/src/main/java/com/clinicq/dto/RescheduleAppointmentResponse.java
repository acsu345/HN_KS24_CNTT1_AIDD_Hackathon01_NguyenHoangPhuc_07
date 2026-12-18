package com.clinicq.dto;

import com.clinicq.model.Appointment;
import com.clinicq.model.AppointmentRescheduleHistory;
import java.util.List;

public class RescheduleAppointmentResponse {
  private final Appointment appointment;
  private final int fee;
  private final List<AppointmentRescheduleHistory> history;

  public RescheduleAppointmentResponse(
      Appointment appointment, int fee, List<AppointmentRescheduleHistory> history) {
    this.appointment = appointment;
    this.fee = fee;
    this.history = history;
  }

  public Appointment getAppointment() {
    return appointment;
  }

  public int getFee() {
    return fee;
  }

  public List<AppointmentRescheduleHistory> getHistory() {
    return history;
  }
}

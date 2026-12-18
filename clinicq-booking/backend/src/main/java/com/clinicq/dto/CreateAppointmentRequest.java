package com.clinicq.dto;

public class CreateAppointmentRequest {
  private Long doctorId;
  private String patientName;
  private String appointmentDate;
  private String startTime;

  public Long getDoctorId() { return doctorId; }
  public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

  public String getPatientName() { return patientName; }
  public void setPatientName(String patientName) { this.patientName = patientName; }

  public String getAppointmentDate() { return appointmentDate; }
  public void setAppointmentDate(String appointmentDate) { this.appointmentDate = appointmentDate; }

  public String getStartTime() { return startTime; }
  public void setStartTime(String startTime) { this.startTime = startTime; }
}

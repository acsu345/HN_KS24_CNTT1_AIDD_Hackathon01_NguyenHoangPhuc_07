package com.clinicq.dto;

import com.clinicq.model.Specialty;

public class DoctorRevenueSummary {
  private final Long doctorId;
  private final String doctorName;
  private final Specialty specialty;
  private final int completedCount;
  private final int cancelledCount;
  private final long totalRevenue;

  public DoctorRevenueSummary(
      Long doctorId,
      String doctorName,
      Specialty specialty,
      int completedCount,
      int cancelledCount,
      long totalRevenue) {
    this.doctorId = doctorId;
    this.doctorName = doctorName;
    this.specialty = specialty;
    this.completedCount = completedCount;
    this.cancelledCount = cancelledCount;
    this.totalRevenue = totalRevenue;
  }

  public Long getDoctorId() {
    return doctorId;
  }

  public String getDoctorName() {
    return doctorName;
  }

  public Specialty getSpecialty() {
    return specialty;
  }

  public int getCompletedCount() {
    return completedCount;
  }

  public int getCancelledCount() {
    return cancelledCount;
  }

  public long getTotalRevenue() {
    return totalRevenue;
  }
}

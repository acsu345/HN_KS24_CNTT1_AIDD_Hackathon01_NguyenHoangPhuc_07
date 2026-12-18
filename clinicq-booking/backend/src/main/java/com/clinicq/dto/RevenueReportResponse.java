package com.clinicq.dto;

import java.util.List;

public class RevenueReportResponse {
  private final String from;
  private final String to;
  private final int completedCount;
  private final int cancelledCount;
  private final long totalRevenue;
  private final List<DoctorRevenueSummary> doctors;

  public RevenueReportResponse(
      String from,
      String to,
      int completedCount,
      int cancelledCount,
      long totalRevenue,
      List<DoctorRevenueSummary> doctors) {
    this.from = from;
    this.to = to;
    this.completedCount = completedCount;
    this.cancelledCount = cancelledCount;
    this.totalRevenue = totalRevenue;
    this.doctors = doctors;
  }

  public String getFrom() {
    return from;
  }

  public String getTo() {
    return to;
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

  public List<DoctorRevenueSummary> getDoctors() {
    return doctors;
  }
}

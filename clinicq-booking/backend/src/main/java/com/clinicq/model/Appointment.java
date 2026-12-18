package com.clinicq.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "appointments")
public class Appointment {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.EAGER, optional = false)
  @JoinColumn(name = "doctor_id", nullable = false)
  private Doctor doctor;

  @Column(name = "patient_name", nullable = false, length = 100)
  private String patientName;

  @Column(name = "appointment_date", nullable = false)
  private LocalDate appointmentDate;

  @JsonFormat(pattern = "HH:mm")
  @Column(name = "start_time", nullable = false)
  private LocalTime startTime;

  @Column(name = "consultation_fee", nullable = false)
  private int consultationFee;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private AppointmentStatus status = AppointmentStatus.BOOKED;

  @Column(name = "reschedule_count", nullable = false)
  private int rescheduleCount = 0;

  @Column(name = "reschedule_fee", nullable = false)
  private int rescheduleFee = 0;

  @JsonFormat(pattern = "HH:mm")
  @Column(name = "arrival_time")
  private LocalTime arrivalTime;

  @Column(name = "service_fee", nullable = false)
  private int serviceFee = 0;

  @Column(name = "discount_code", length = 20)
  private String discountCode;

  @Column(name = "discount_amount", nullable = false)
  private int discountAmount = 0;

  @Column(name = "total_amount", nullable = false)
  private int totalAmount = 0;

  @Column(name = "completed_date")
  private LocalDate completedDate;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public Doctor getDoctor() { return doctor; }
  public void setDoctor(Doctor doctor) { this.doctor = doctor; }

  public String getPatientName() { return patientName; }
  public void setPatientName(String patientName) { this.patientName = patientName; }

  public LocalDate getAppointmentDate() { return appointmentDate; }
  public void setAppointmentDate(LocalDate appointmentDate) { this.appointmentDate = appointmentDate; }

  public LocalTime getStartTime() { return startTime; }
  public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

  public int getConsultationFee() { return consultationFee; }
  public void setConsultationFee(int consultationFee) { this.consultationFee = consultationFee; }

  public AppointmentStatus getStatus() { return status; }
  public void setStatus(AppointmentStatus status) { this.status = status; }

  public int getRescheduleCount() { return rescheduleCount; }
  public void setRescheduleCount(int rescheduleCount) { this.rescheduleCount = rescheduleCount; }

  public int getRescheduleFee() { return rescheduleFee; }
  public void setRescheduleFee(int rescheduleFee) { this.rescheduleFee = rescheduleFee; }

  public LocalTime getArrivalTime() { return arrivalTime; }
  public void setArrivalTime(LocalTime arrivalTime) { this.arrivalTime = arrivalTime; }

  public int getServiceFee() { return serviceFee; }
  public void setServiceFee(int serviceFee) { this.serviceFee = serviceFee; }

  public String getDiscountCode() { return discountCode; }
  public void setDiscountCode(String discountCode) { this.discountCode = discountCode; }

  public int getDiscountAmount() { return discountAmount; }
  public void setDiscountAmount(int discountAmount) { this.discountAmount = discountAmount; }

  public int getTotalAmount() { return totalAmount; }
  public void setTotalAmount(int totalAmount) { this.totalAmount = totalAmount; }

  public LocalDate getCompletedDate() { return completedDate; }
  public void setCompletedDate(LocalDate completedDate) { this.completedDate = completedDate; }
}

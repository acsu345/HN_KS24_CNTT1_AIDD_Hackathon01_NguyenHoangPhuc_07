package com.clinicq.service;

import com.clinicq.dto.CheckInRequest;
import com.clinicq.dto.CompleteAppointmentRequest;
import com.clinicq.dto.CreateAppointmentRequest;
import com.clinicq.dto.DoctorRevenueSummary;
import com.clinicq.dto.RescheduleAppointmentRequest;
import com.clinicq.dto.RescheduleAppointmentResponse;
import com.clinicq.dto.RevenueReportResponse;
import com.clinicq.exception.ApiException;
import com.clinicq.model.Appointment;
import com.clinicq.model.AppointmentRescheduleHistory;
import com.clinicq.model.AppointmentStatus;
import com.clinicq.model.Doctor;
import com.clinicq.model.Specialty;
import com.clinicq.repository.AppointmentRepository;
import com.clinicq.repository.AppointmentRescheduleHistoryRepository;
import com.clinicq.repository.DoctorRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppointmentService {
  public static final LocalTime MORNING_FIRST_SLOT = LocalTime.of(8, 0);
  public static final LocalTime MORNING_LAST_SLOT = LocalTime.of(11, 30);
  public static final LocalTime AFTERNOON_FIRST_SLOT = LocalTime.of(13, 30);
  public static final LocalTime AFTERNOON_LAST_SLOT = LocalTime.of(16, 30);
  public static final int MAX_RESCHEDULE_COUNT = 2;
  public static final int MAX_RESCHEDULE_ADVANCE_DAYS = 14;
  /** Every status except CANCELLED keeps the doctor's slot. */
  private static final List<AppointmentStatus> SLOT_HOLDING_STATUSES =
      List.of(AppointmentStatus.BOOKED, AppointmentStatus.CHECKED_IN, AppointmentStatus.COMPLETED);

  private final AppointmentRepository appointmentRepository;
  private final DoctorRepository doctorRepository;
  private final AppointmentRescheduleHistoryRepository historyRepository;
  private final String configuredToday;

  public AppointmentService(
      AppointmentRepository appointmentRepository,
      DoctorRepository doctorRepository,
      AppointmentRescheduleHistoryRepository historyRepository,
      @Value("${clinicq.today:2026-12-23}") String configuredToday) {
    this.appointmentRepository = appointmentRepository;
    this.doctorRepository = doctorRepository;
    this.historyRepository = historyRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** Any real clock time written as HH:mm (00:00 - 23:59). */
  public LocalTime parseClockTime(String rawTime, String fieldName) {
    if (rawTime == null || !rawTime.matches("^\\d{2}:\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid HH:mm time");
    }
    try {
      return LocalTime.parse(rawTime);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid time");
    }
  }

  /** A slot starts at :00 or :30, from 08:00 to 11:30 or from 13:30 to 16:30, and lasts 30 minutes. */
  public LocalTime parseSlotTime(String rawTime, String fieldName) {
    LocalTime time = parseClockTime(rawTime, fieldName);
    boolean onGrid = time.getMinute() == 0 || time.getMinute() == 30;
    boolean morning = !time.isBefore(MORNING_FIRST_SLOT) && !time.isAfter(MORNING_LAST_SLOT);
    boolean afternoon = !time.isBefore(AFTERNOON_FIRST_SLOT) && !time.isAfter(AFTERNOON_LAST_SLOT);
    if (!onGrid || !(morning || afternoon)) {
      throw new ApiException(HttpStatus.BAD_REQUEST,
          fieldName + " must be a slot at :00 or :30, 08:00-11:30 or 13:30-16:30");
    }
    return time;
  }

  public static final int CHECK_IN_GRACE_MINUTES = 15;

  public List<Doctor> listDoctors() {
    return doctorRepository.findAllByOrderByIdAsc();
  }

  public List<Appointment> listAppointments(String statusFilter, String patientFilter) {
    return listAppointments(statusFilter, patientFilter, null);
  }

  public List<Appointment> listAppointments(
      String statusFilter, String patientFilter, String specialtyFilter) {
    AppointmentStatus status = null;
    if (statusFilter != null && !statusFilter.trim().isEmpty()) {
      try {
        status = AppointmentStatus.valueOf(statusFilter.trim());
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    Specialty specialty = null;
    if (specialtyFilter != null && !specialtyFilter.trim().isEmpty()) {
      try {
        specialty = Specialty.valueOf(specialtyFilter.trim().toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid specialty filter");
      }
    }

    String normalizedPatient = patientFilter == null ? "" : patientFilter.trim().toLowerCase(Locale.ROOT);

    List<Appointment> appointments = appointmentRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final AppointmentStatus targetStatus = status;
      appointments = appointments.stream().filter(a -> a.getStatus() == targetStatus).toList();
    }
    if (specialty != null) {
      final Specialty targetSpecialty = specialty;
      appointments = appointments.stream()
          .filter(a -> a.getDoctor() != null && a.getDoctor().getSpecialty() == targetSpecialty)
          .toList();
    }
    if (!normalizedPatient.isEmpty()) {
      appointments = appointments.stream()
          .filter(a -> a.getPatientName() != null
              && a.getPatientName().toLowerCase(Locale.ROOT).contains(normalizedPatient))
          .toList();
    }
    return appointments;
  }

  public Appointment checkInAppointment(Long appointmentId, CheckInRequest request) {
    Appointment appointment = appointmentRepository.findById(appointmentId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));

    LocalTime arrivalTime = parseClockTime(request == null ? null : request.getArrivalTime(), "arrivalTime");

    if (appointment.getStatus() != AppointmentStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED appointments can check in");
    }
    if (!appointment.getAppointmentDate().equals(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed on the appointment date");
    }

    LocalTime latestAllowedArrival = appointment.getStartTime().plusMinutes(CHECK_IN_GRACE_MINUTES);
    if (arrivalTime.isAfter(latestAllowedArrival)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "Check-in rejected: arrival time is more than 15 minutes late");
    }

    appointment.setStatus(AppointmentStatus.CHECKED_IN);
    appointment.setArrivalTime(arrivalTime);
    return appointmentRepository.save(appointment);
  }

  /** Calculates (baseAmount * percent / 100) rounded half-up to the nearest 1,000 VND. */
  public int roundPercentageToThousand(long baseAmount, int percent) {
    if (baseAmount <= 0 || percent <= 0) {
      return 0;
    }
    return BigDecimal.valueOf(baseAmount)
        .multiply(BigDecimal.valueOf(percent))
        .divide(BigDecimal.valueOf(100_000L), 0, RoundingMode.HALF_UP)
        .intValueExact() * 1000;
  }

  @Transactional
  public RescheduleAppointmentResponse rescheduleAppointment(
      Long appointmentId, RescheduleAppointmentRequest request) {
    Appointment appointment = appointmentRepository.findById(appointmentId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));

    if (appointment.getStatus() != AppointmentStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED appointments can be rescheduled");
    }

    LocalDate today = getToday();
    LocalDate oldDate = appointment.getAppointmentDate();
    if (oldDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Past appointments cannot be rescheduled");
    }
    if (appointment.getRescheduleCount() >= MAX_RESCHEDULE_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum reschedule limit (2) reached");
    }

    LocalDate newDate = parseStrictDate(request == null ? null : request.getNewDate(), "newDate");
    LocalTime newStartTime = parseSlotTime(request == null ? null : request.getNewStartTime(), "newStartTime");

    LocalDate maxAllowedDate = today.plusDays(MAX_RESCHEDULE_ADVANCE_DAYS);
    if (!newDate.isAfter(today) || newDate.isAfter(maxAllowedDate)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "newDate must be within (TODAY, TODAY + 14 days]");
    }

    LocalTime oldStartTime = appointment.getStartTime();
    if (newDate.equals(oldDate) && newStartTime.equals(oldStartTime)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "New date and time must differ from current appointment");
    }

    if (hasConflict(appointment.getDoctor().getId(), newDate, newStartTime)) {
      throw new ApiException(HttpStatus.CONFLICT, "Doctor already has an appointment in this slot");
    }

    long daysNotice = ChronoUnit.DAYS.between(today, oldDate);
    int feePercent = daysNotice >= 3 ? 0 : (daysNotice >= 1 ? 15 : 30);
    int fee = roundPercentageToThousand(appointment.getConsultationFee(), feePercent);

    appointment.setAppointmentDate(newDate);
    appointment.setStartTime(newStartTime);
    appointment.setRescheduleCount(appointment.getRescheduleCount() + 1);
    appointment.setRescheduleFee(appointment.getRescheduleFee() + fee);
    Appointment saved = appointmentRepository.save(appointment);

    AppointmentRescheduleHistory historyEntry = new AppointmentRescheduleHistory();
    historyEntry.setAppointment(saved);
    historyEntry.setOldDate(oldDate);
    historyEntry.setOldStartTime(oldStartTime);
    historyEntry.setNewDate(newDate);
    historyEntry.setNewStartTime(newStartTime);
    historyEntry.setRescheduleFee(fee);
    historyEntry.setExecutedDate(today);
    historyRepository.save(historyEntry);

    List<AppointmentRescheduleHistory> history =
        historyRepository.findByAppointmentIdOrderByIdAsc(saved.getId());
    return new RescheduleAppointmentResponse(saved, fee, history);
  }

  public List<AppointmentRescheduleHistory> getRescheduleHistory(Long appointmentId) {
    if (!appointmentRepository.existsById(appointmentId)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Appointment not found");
    }
    return historyRepository.findByAppointmentIdOrderByIdAsc(appointmentId);
  }

  public static final String DISCOUNT_CODE_HEALTH10 = "HEALTH10";
  public static final int MAX_DISCOUNT_AMOUNT = 50_000;

  private int parseServiceFee(Object rawFee) {
    if (rawFee == null) {
      return 0;
    }
    if (rawFee instanceof Integer integerFee) {
      if (integerFee < 0) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "serviceFee must be a non-negative integer");
      }
      return integerFee;
    }
    if (rawFee instanceof Long longFee) {
      if (longFee < 0 || longFee > Integer.MAX_VALUE) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "serviceFee must be a non-negative integer");
      }
      return longFee.intValue();
    }
    throw new ApiException(HttpStatus.BAD_REQUEST, "serviceFee must be a non-negative integer");
  }

  @Transactional
  public Appointment completeAppointment(Long appointmentId, CompleteAppointmentRequest request) {
    Appointment appointment = appointmentRepository.findById(appointmentId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));

    if (appointment.getStatus() != AppointmentStatus.CHECKED_IN) {
      throw new ApiException(HttpStatus.CONFLICT, "Only CHECKED_IN appointments can be completed");
    }

    int serviceFee = parseServiceFee(request == null ? null : request.getServiceFee());
    String rawDiscountCode = request == null ? null : request.getDiscountCode();

    String appliedDiscountCode = null;
    int discountAmount = 0;
    if (rawDiscountCode != null && !rawDiscountCode.isEmpty()) {
      if (!DISCOUNT_CODE_HEALTH10.equals(rawDiscountCode)) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid discount code");
      }
      appliedDiscountCode = DISCOUNT_CODE_HEALTH10;
      long discountBase = (long) appointment.getConsultationFee() + serviceFee;
      discountAmount = Math.min(MAX_DISCOUNT_AMOUNT, roundPercentageToThousand(discountBase, 10));
    }

    int totalAmount = appointment.getConsultationFee()
        + appointment.getRescheduleFee()
        + serviceFee
        - discountAmount;

    appointment.setServiceFee(serviceFee);
    appointment.setDiscountCode(appliedDiscountCode);
    appointment.setDiscountAmount(discountAmount);
    appointment.setTotalAmount(totalAmount);
    appointment.setCompletedDate(getToday());
    appointment.setStatus(AppointmentStatus.COMPLETED);
    return appointmentRepository.save(appointment);
  }

  public RevenueReportResponse getRevenueReport(String rawFrom, String rawTo) {
    LocalDate from = parseStrictDate(rawFrom, "from");
    LocalDate to = parseStrictDate(rawTo, "to");
    if (from.isAfter(to)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from must not be after to");
    }

    List<Doctor> doctors = doctorRepository.findAllByOrderByIdAsc();
    List<Appointment> appointments = appointmentRepository.findAllByOrderByIdAsc();

    Map<Long, Integer> completedByDoctor = new HashMap<>();
    Map<Long, Integer> cancelledByDoctor = new HashMap<>();
    Map<Long, Long> revenueByDoctor = new HashMap<>();

    for (Appointment appointment : appointments) {
      if (appointment.getDoctor() == null) {
        continue;
      }
      Long doctorId = appointment.getDoctor().getId();
      if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
        LocalDate completedDate = appointment.getCompletedDate();
        if (completedDate != null && !completedDate.isBefore(from) && !completedDate.isAfter(to)) {
          completedByDoctor.merge(doctorId, 1, Integer::sum);
          revenueByDoctor.merge(doctorId, (long) appointment.getTotalAmount(), Long::sum);
        }
      } else if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
        LocalDate appointmentDate = appointment.getAppointmentDate();
        if (appointmentDate != null && !appointmentDate.isBefore(from) && !appointmentDate.isAfter(to)) {
          cancelledByDoctor.merge(doctorId, 1, Integer::sum);
        }
      }
    }

    List<DoctorRevenueSummary> summaries = new ArrayList<>();
    int totalCompleted = 0;
    int totalCancelled = 0;
    long totalRevenue = 0;

    for (Doctor doctor : doctors) {
      int completed = completedByDoctor.getOrDefault(doctor.getId(), 0);
      int cancelled = cancelledByDoctor.getOrDefault(doctor.getId(), 0);
      long revenue = revenueByDoctor.getOrDefault(doctor.getId(), 0L);

      totalCompleted += completed;
      totalCancelled += cancelled;
      totalRevenue += revenue;

      summaries.add(new DoctorRevenueSummary(
          doctor.getId(),
          doctor.getName(),
          doctor.getSpecialty(),
          completed,
          cancelled,
          revenue));
    }

    return new RevenueReportResponse(
        from.toString(),
        to.toString(),
        totalCompleted,
        totalCancelled,
        totalRevenue,
        summaries);
  }

  private boolean hasConflict(Long doctorId, LocalDate date, LocalTime startTime) {
    return !appointmentRepository
        .findByDoctorIdAndAppointmentDateAndStartTimeAndStatusIn(doctorId, date, startTime, SLOT_HOLDING_STATUSES)
        .isEmpty();
  }

  public Appointment createAppointment(CreateAppointmentRequest request) {
    if (request == null || request.getPatientName() == null || request.getPatientName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "patientName is required");
    }
    if (request.getDoctorId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "doctorId is required");
    }
    Doctor doctor = doctorRepository.findById(request.getDoctorId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Doctor not found"));
    LocalDate appointmentDate = parseStrictDate(request.getAppointmentDate(), "appointmentDate");
    LocalTime startTime = parseSlotTime(request.getStartTime(), "startTime");
    if (appointmentDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "appointmentDate cannot be in the past");
    }
    if (hasConflict(doctor.getId(), appointmentDate, startTime)) {
      throw new ApiException(HttpStatus.CONFLICT, "Doctor already has an appointment in this slot");
    }

    Appointment appointment = new Appointment();
    appointment.setDoctor(doctor);
    appointment.setPatientName(request.getPatientName().trim());
    appointment.setAppointmentDate(appointmentDate);
    appointment.setStartTime(startTime);
    appointment.setConsultationFee(doctor.getConsultationFee());
    appointment.setStatus(AppointmentStatus.BOOKED);
    return appointmentRepository.save(appointment);
  }
}

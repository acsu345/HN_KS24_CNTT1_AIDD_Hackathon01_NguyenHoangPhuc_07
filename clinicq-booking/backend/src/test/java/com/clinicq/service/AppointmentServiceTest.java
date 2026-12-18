package com.clinicq.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.clinicq.dto.CheckInRequest;
import com.clinicq.dto.CompleteAppointmentRequest;
import com.clinicq.dto.CreateAppointmentRequest;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {
  @Mock
  private AppointmentRepository appointmentRepository;

  @Mock
  private DoctorRepository doctorRepository;

  @Mock
  private AppointmentRescheduleHistoryRepository historyRepository;

  private AppointmentService service;

  private Doctor generalDoctor;
  private Doctor pediatricsDoctor;

  @BeforeEach
  void setUp() {
    service = new AppointmentService(
        appointmentRepository, doctorRepository, historyRepository, "2026-12-23");

    generalDoctor = new Doctor();
    generalDoctor.setId(1L);
    generalDoctor.setName("Nguyen Thi Lan");
    generalDoctor.setSpecialty(Specialty.GENERAL);
    generalDoctor.setConsultationFee(150000);

    pediatricsDoctor = new Doctor();
    pediatricsDoctor.setId(3L);
    pediatricsDoctor.setName("Le Minh Tuan");
    pediatricsDoctor.setSpecialty(Specialty.PEDIATRICS);
    pediatricsDoctor.setConsultationFee(200000);
  }

  private Appointment buildAppointment(
      Long id, Doctor doctor, String patientName, LocalDate date, LocalTime time, AppointmentStatus status) {
    Appointment appointment = new Appointment();
    appointment.setId(id);
    appointment.setDoctor(doctor);
    appointment.setPatientName(patientName);
    appointment.setAppointmentDate(date);
    appointment.setStartTime(time);
    appointment.setConsultationFee(doctor.getConsultationFee());
    appointment.setStatus(status);
    return appointment;
  }

  @Test
  void listAppointments_filtersByTrimmedCaseInsensitivePatientAndSpecialtyAndStatus() {
    Appointment a1 = buildAppointment(1L, generalDoctor, "Nguyen Van An",
        LocalDate.of(2026, 12, 23), LocalTime.of(8, 0), AppointmentStatus.BOOKED);
    Appointment a2 = buildAppointment(2L, pediatricsDoctor, "Nguyen Minh Khang",
        LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), AppointmentStatus.CHECKED_IN);
    Appointment a3 = buildAppointment(3L, generalDoctor, "Tran Thi Bich",
        LocalDate.of(2026, 12, 23), LocalTime.of(10, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findAllByOrderByIdAsc()).thenReturn(List.of(a1, a2, a3));

    List<Appointment> byName = service.listAppointments(null, "  nguyen  ", null);
    assertEquals(List.of(a1, a2), byName);

    List<Appointment> blankName = service.listAppointments(null, "   ", null);
    assertEquals(List.of(a1, a2, a3), blankName);

    List<Appointment> combined = service.listAppointments("BOOKED", "nguyen", "GENERAL");
    assertEquals(List.of(a1), combined);
  }

  @Test
  void listAppointments_rejectsInvalidSpecialtyOrStatus() {
    ApiException badSpecialty = assertThrows(
        ApiException.class, () -> service.listAppointments(null, null, "CARDIOLOGY"));
    assertEquals(HttpStatus.BAD_REQUEST, badSpecialty.getStatus());

    ApiException badStatus = assertThrows(
        ApiException.class, () -> service.listAppointments("UNKNOWN", null, null));
    assertEquals(HttpStatus.BAD_REQUEST, badStatus.getStatus());
  }

  @Test
  void checkInAppointment_succeedsUpToFifteenMinutesLate() {
    Appointment appointment = buildAppointment(1L, generalDoctor, "Nguyen Van An",
        LocalDate.of(2026, 12, 23), LocalTime.of(8, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
    when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

    CheckInRequest request = new CheckInRequest();
    request.setArrivalTime("08:15");

    Appointment result = service.checkInAppointment(1L, request);
    assertEquals(AppointmentStatus.CHECKED_IN, result.getStatus());
    assertEquals(LocalTime.of(8, 15), result.getArrivalTime());
  }

  @Test
  void checkInAppointment_rejectsMoreThanFifteenMinutesLateAndKeepsBooked() {
    Appointment appointment = buildAppointment(1L, generalDoctor, "Nguyen Van An",
        LocalDate.of(2026, 12, 23), LocalTime.of(8, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));

    CheckInRequest request = new CheckInRequest();
    request.setArrivalTime("08:16");

    ApiException ex = assertThrows(ApiException.class, () -> service.checkInAppointment(1L, request));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    assertEquals(AppointmentStatus.BOOKED, appointment.getStatus());
    assertNull(appointment.getArrivalTime());
    verify(appointmentRepository, never()).save(any());
  }

  @Test
  void checkInAppointment_returnsExpectedErrorCodesForNotFoundBadTimeWrongStatusWrongDate() {
    when(appointmentRepository.findById(999L)).thenReturn(Optional.empty());
    CheckInRequest validRequest = new CheckInRequest();
    validRequest.setArrivalTime("08:00");

    ApiException notFound = assertThrows(
        ApiException.class, () -> service.checkInAppointment(999L, validRequest));
    assertEquals(HttpStatus.NOT_FOUND, notFound.getStatus());

    Appointment todayBooked = buildAppointment(1L, generalDoctor, "Nguyen Van An",
        LocalDate.of(2026, 12, 23), LocalTime.of(8, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(1L)).thenReturn(Optional.of(todayBooked));

    CheckInRequest badTimeReq = new CheckInRequest();
    badTimeReq.setArrivalTime("25:99");
    ApiException badTime = assertThrows(
        ApiException.class, () -> service.checkInAppointment(1L, badTimeReq));
    assertEquals(HttpStatus.BAD_REQUEST, badTime.getStatus());

    Appointment checkedIn = buildAppointment(3L, pediatricsDoctor, "Le Hoang Nam",
        LocalDate.of(2026, 12, 23), LocalTime.of(8, 30), AppointmentStatus.CHECKED_IN);
    when(appointmentRepository.findById(3L)).thenReturn(Optional.of(checkedIn));
    ApiException wrongStatus = assertThrows(
        ApiException.class, () -> service.checkInAppointment(3L, validRequest));
    assertEquals(HttpStatus.CONFLICT, wrongStatus.getStatus());

    Appointment otherDate = buildAppointment(4L, pediatricsDoctor, "Pham Minh Chau",
        LocalDate.of(2026, 12, 24), LocalTime.of(9, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(4L)).thenReturn(Optional.of(otherDate));
    ApiException wrongDate = assertThrows(
        ApiException.class, () -> service.checkInAppointment(4L, validRequest));
    assertEquals(HttpStatus.CONFLICT, wrongDate.getStatus());
  }

  @Test
  void rescheduleAppointment_chargesZeroFifteenThirtyPercentWithRoundingAndRecordsHistory() {
    // >= 3 days notice: 0%
    Appointment threeDays = buildAppointment(5L, pediatricsDoctor, "Do Thanh Tam",
        LocalDate.of(2026, 12, 26), LocalTime.of(10, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(5L)).thenReturn(Optional.of(threeDays));
    when(appointmentRepository.findByDoctorIdAndAppointmentDateAndStartTimeAndStatusIn(
        any(), any(), any(), any())).thenReturn(List.of());
    when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
    when(historyRepository.save(any(AppointmentRescheduleHistory.class))).thenAnswer(inv -> inv.getArgument(0));
    when(historyRepository.findByAppointmentIdOrderByIdAsc(5L)).thenReturn(List.of(new AppointmentRescheduleHistory()));

    RescheduleAppointmentRequest req3 = new RescheduleAppointmentRequest();
    req3.setNewDate("2027-01-06"); // TODAY + 14 days (inclusive boundary)
    req3.setNewStartTime("13:30");

    RescheduleAppointmentResponse res3 = service.rescheduleAppointment(5L, req3);
    assertEquals(0, res3.getFee());
    assertEquals(1, res3.getAppointment().getRescheduleCount());
    assertEquals(0, res3.getAppointment().getRescheduleFee());
    assertEquals(pediatricsDoctor, res3.getAppointment().getDoctor());
    assertEquals(200000, res3.getAppointment().getConsultationFee());

    // 1-2 days notice with rounding: 230,000 * 15% = 34,500 -> 35,000
    Doctor doc4 = new Doctor();
    doc4.setId(4L);
    doc4.setName("Pham Thu Trang");
    doc4.setSpecialty(Specialty.PEDIATRICS);
    doc4.setConsultationFee(230000);
    Appointment oneDay = buildAppointment(4L, doc4, "Pham Minh Chau",
        LocalDate.of(2026, 12, 24), LocalTime.of(9, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(4L)).thenReturn(Optional.of(oneDay));
    when(historyRepository.findByAppointmentIdOrderByIdAsc(4L)).thenReturn(List.of(new AppointmentRescheduleHistory()));

    RescheduleAppointmentRequest req1 = new RescheduleAppointmentRequest();
    req1.setNewDate("2026-12-27");
    req1.setNewStartTime("14:00");

    RescheduleAppointmentResponse res1 = service.rescheduleAppointment(4L, req1);
    assertEquals(35000, res1.getFee());
    assertEquals(35000, res1.getAppointment().getRescheduleFee());
    assertEquals(1, res1.getAppointment().getRescheduleCount());

    // 0 days notice (same day): 185,000 * 30% = 55,500 -> 56,000
    Doctor doc2 = new Doctor();
    doc2.setId(2L);
    doc2.setName("Tran Van Hung");
    doc2.setSpecialty(Specialty.GENERAL);
    doc2.setConsultationFee(185000);
    Appointment sameDay = buildAppointment(2L, doc2, "Tran Thi Bich",
        LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(2L)).thenReturn(Optional.of(sameDay));
    when(historyRepository.findByAppointmentIdOrderByIdAsc(2L)).thenReturn(List.of(new AppointmentRescheduleHistory()));

    RescheduleAppointmentRequest req0 = new RescheduleAppointmentRequest();
    req0.setNewDate("2026-12-24");
    req0.setNewStartTime("10:00");

    RescheduleAppointmentResponse res0 = service.rescheduleAppointment(2L, req0);
    assertEquals(56000, res0.getFee());
    assertEquals(56000, res0.getAppointment().getRescheduleFee());
  }

  @Test
  void rescheduleAppointment_allowsSecondRescheduleAndRejectsThirdOrConflictsOrInvalidDates() {
    Doctor doc6 = new Doctor();
    doc6.setId(6L);
    doc6.setName("Vo Ngoc Anh");
    doc6.setSpecialty(Specialty.DERMATOLOGY);
    doc6.setConsultationFee(320000);

    // Second reschedule (count 1 -> 2) succeeds and accumulates fee
    Appointment second = buildAppointment(21L, doc6, "Tran Quoc Viet",
        LocalDate.of(2026, 12, 30), LocalTime.of(13, 30), AppointmentStatus.BOOKED);
    second.setRescheduleCount(1);
    second.setRescheduleFee(48000);
    when(appointmentRepository.findById(21L)).thenReturn(Optional.of(second));
    when(appointmentRepository.findByDoctorIdAndAppointmentDateAndStartTimeAndStatusIn(
        eq(6L), eq(LocalDate.of(2026, 12, 31)), eq(LocalTime.of(14, 0)), any())).thenReturn(List.of());
    when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
    when(historyRepository.save(any(AppointmentRescheduleHistory.class))).thenAnswer(inv -> inv.getArgument(0));
    when(historyRepository.findByAppointmentIdOrderByIdAsc(21L)).thenReturn(List.of());

    RescheduleAppointmentRequest reqSecond = new RescheduleAppointmentRequest();
    reqSecond.setNewDate("2026-12-31");
    reqSecond.setNewStartTime("14:00");
    RescheduleAppointmentResponse resSecond = service.rescheduleAppointment(21L, reqSecond);
    assertEquals(2, resSecond.getAppointment().getRescheduleCount());
    assertEquals(0, resSecond.getFee());
    assertEquals(48000, resSecond.getAppointment().getRescheduleFee());

    // Third reschedule -> 409
    RescheduleAppointmentRequest reqThird = new RescheduleAppointmentRequest();
    reqThird.setNewDate("2027-01-02");
    reqThird.setNewStartTime("15:00");
    ApiException thirdEx = assertThrows(ApiException.class, () -> service.rescheduleAppointment(21L, reqThird));
    assertEquals(HttpStatus.CONFLICT, thirdEx.getStatus());

    // Past appointment -> 409
    Appointment past = buildAppointment(10L, generalDoctor, "Dang Thu Thao",
        LocalDate.of(2026, 12, 20), LocalTime.of(9, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(10L)).thenReturn(Optional.of(past));
    ApiException pastEx = assertThrows(ApiException.class, () -> service.rescheduleAppointment(10L, reqThird));
    assertEquals(HttpStatus.CONFLICT, pastEx.getStatus());

    // newDate == TODAY (not strictly after TODAY) or > TODAY + 14 -> 400
    Appointment future = buildAppointment(11L, pediatricsDoctor, "Ngo Minh Khoa",
        LocalDate.of(2026, 12, 29), LocalTime.of(8, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(11L)).thenReturn(Optional.of(future));

    RescheduleAppointmentRequest todayTarget = new RescheduleAppointmentRequest();
    todayTarget.setNewDate("2026-12-23");
    todayTarget.setNewStartTime("08:00");
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.rescheduleAppointment(11L, todayTarget)).getStatus());

    RescheduleAppointmentRequest day15Target = new RescheduleAppointmentRequest();
    day15Target.setNewDate("2027-01-07");
    day15Target.setNewStartTime("08:00");
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.rescheduleAppointment(11L, day15Target)).getStatus());

    // Same date & time -> 400
    RescheduleAppointmentRequest sameTarget = new RescheduleAppointmentRequest();
    sameTarget.setNewDate("2026-12-29");
    sameTarget.setNewStartTime("08:00");
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.rescheduleAppointment(11L, sameTarget)).getStatus());

    // Conflicting slot -> 409
    RescheduleAppointmentRequest conflictTarget = new RescheduleAppointmentRequest();
    conflictTarget.setNewDate("2026-12-24");
    conflictTarget.setNewStartTime("09:00");
    when(appointmentRepository.findByDoctorIdAndAppointmentDateAndStartTimeAndStatusIn(
        eq(3L), eq(LocalDate.of(2026, 12, 24)), eq(LocalTime.of(9, 0)), any()))
        .thenReturn(List.of(buildAppointment(99L, pediatricsDoctor, "Other",
            LocalDate.of(2026, 12, 24), LocalTime.of(9, 0), AppointmentStatus.BOOKED)));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.rescheduleAppointment(11L, conflictTarget)).getStatus());
  }

  @Test
  void completeAppointment_calculatesTotalsAndEnforcesHealth10AndBlocksPostComplete() {
    // 1) Without discountCode & omitted serviceFee -> defaults to 0
    Appointment checkedIn1 = buildAppointment(3L, pediatricsDoctor, "Le Hoang Nam",
        LocalDate.of(2026, 12, 23), LocalTime.of(8, 30), AppointmentStatus.CHECKED_IN);
    when(appointmentRepository.findById(3L)).thenReturn(Optional.of(checkedIn1));
    when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

    Appointment done1 = service.completeAppointment(3L, null);
    assertEquals(AppointmentStatus.COMPLETED, done1.getStatus());
    assertEquals(0, done1.getServiceFee());
    assertNull(done1.getDiscountCode());
    assertEquals(0, done1.getDiscountAmount());
    assertEquals(200000, done1.getTotalAmount());
    assertEquals(LocalDate.of(2026, 12, 23), done1.getCompletedDate());

    // After COMPLETED -> check-in and reschedule blocked with 409
    CheckInRequest checkInReq = new CheckInRequest();
    checkInReq.setArrivalTime("08:30");
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.checkInAppointment(3L, checkInReq)).getStatus());

    RescheduleAppointmentRequest reschedReq = new RescheduleAppointmentRequest();
    reschedReq.setNewDate("2026-12-28");
    reschedReq.setNewStartTime("09:00");
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.rescheduleAppointment(3L, reschedReq)).getStatus());

    // 2) HEALTH10 below cap with rounding: (185,000 + 120,000) * 10% = 30,500 -> 31,000
    Doctor doc2 = new Doctor();
    doc2.setId(2L);
    doc2.setName("Tran Van Hung");
    doc2.setSpecialty(Specialty.GENERAL);
    doc2.setConsultationFee(185000);
    Appointment checkedIn2 = buildAppointment(9L, doc2, "Hoang Gia Bao",
        LocalDate.of(2026, 12, 23), LocalTime.of(13, 30), AppointmentStatus.CHECKED_IN);
    when(appointmentRepository.findById(9L)).thenReturn(Optional.of(checkedIn2));

    CompleteAppointmentRequest reqBelowCap = new CompleteAppointmentRequest();
    reqBelowCap.setServiceFee(120000);
    reqBelowCap.setDiscountCode("HEALTH10");
    Appointment done2 = service.completeAppointment(9L, reqBelowCap);
    assertEquals("HEALTH10", done2.getDiscountCode());
    assertEquals(31000, done2.getDiscountAmount());
    assertEquals(274000, done2.getTotalAmount());

    // 3) HEALTH10 hits 50,000 cap AND does not apply to rescheduleFee
    Doctor doc6 = new Doctor();
    doc6.setId(6L);
    doc6.setName("Vo Ngoc Anh");
    doc6.setSpecialty(Specialty.DERMATOLOGY);
    doc6.setConsultationFee(320000);

    Appointment checkedInWithResched = buildAppointment(17L, doc6, "Kieu Minh Duc",
        LocalDate.of(2026, 12, 23), LocalTime.of(15, 30), AppointmentStatus.CHECKED_IN);
    checkedInWithResched.setRescheduleFee(48000);
    when(appointmentRepository.findById(17L)).thenReturn(Optional.of(checkedInWithResched));

    CompleteAppointmentRequest reqResched = new CompleteAppointmentRequest();
    reqResched.setServiceFee(0);
    reqResched.setDiscountCode("HEALTH10");
    Appointment done3 = service.completeAppointment(17L, reqResched);
    // 10% of 320,000 = 32,000 (NOT 10% of 368,000 = 37,000)
    assertEquals(32000, done3.getDiscountAmount());
    assertEquals(336000, done3.getTotalAmount());

    Appointment checkedInCap = buildAppointment(16L, doc6, "Cao Bao Ngoc",
        LocalDate.of(2026, 12, 23), LocalTime.of(14, 30), AppointmentStatus.CHECKED_IN);
    when(appointmentRepository.findById(16L)).thenReturn(Optional.of(checkedInCap));
    CompleteAppointmentRequest reqCap = new CompleteAppointmentRequest();
    reqCap.setServiceFee(300000);
    reqCap.setDiscountCode("HEALTH10");
    Appointment doneCap = service.completeAppointment(16L, reqCap);
    assertEquals(50000, doneCap.getDiscountAmount());
    assertEquals(570000, doneCap.getTotalAmount());
  }

  @Test
  void completeAppointment_rejectsInvalidInputsAndStatuses() {
    when(appointmentRepository.findById(999L)).thenReturn(Optional.empty());
    assertEquals(HttpStatus.NOT_FOUND,
        assertThrows(ApiException.class, () -> service.completeAppointment(999L, null)).getStatus());

    Appointment booked = buildAppointment(1L, generalDoctor, "Nguyen Van An",
        LocalDate.of(2026, 12, 23), LocalTime.of(8, 0), AppointmentStatus.BOOKED);
    when(appointmentRepository.findById(1L)).thenReturn(Optional.of(booked));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.completeAppointment(1L, null)).getStatus());

    Appointment checkedIn = buildAppointment(3L, pediatricsDoctor, "Le Hoang Nam",
        LocalDate.of(2026, 12, 23), LocalTime.of(8, 30), AppointmentStatus.CHECKED_IN);
    when(appointmentRepository.findById(3L)).thenReturn(Optional.of(checkedIn));

    CompleteAppointmentRequest negFee = new CompleteAppointmentRequest();
    negFee.setServiceFee(-1000);
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.completeAppointment(3L, negFee)).getStatus());

    CompleteAppointmentRequest decimalFee = new CompleteAppointmentRequest();
    decimalFee.setServiceFee(100.5);
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.completeAppointment(3L, decimalFee)).getStatus());

    CompleteAppointmentRequest lowercaseCode = new CompleteAppointmentRequest();
    lowercaseCode.setDiscountCode("health10");
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.completeAppointment(3L, lowercaseCode)).getStatus());

    CompleteAppointmentRequest paddedCode = new CompleteAppointmentRequest();
    paddedCode.setDiscountCode(" HEALTH10 ");
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.completeAppointment(3L, paddedCode)).getStatus());
  }

  @Test
  void getRevenueReport_returnsAllDoctorsByIdAndCountsCompletedCancelledIgnoringBookedCheckedIn() {
    Doctor doc2 = new Doctor();
    doc2.setId(2L);
    doc2.setName("Tran Van Hung");
    doc2.setSpecialty(Specialty.GENERAL);
    doc2.setConsultationFee(185000);

    when(doctorRepository.findAllByOrderByIdAsc()).thenReturn(List.of(generalDoctor, doc2, pediatricsDoctor));

    Appointment booked = buildAppointment(1L, generalDoctor, "A",
        LocalDate.of(2026, 12, 15), LocalTime.of(8, 0), AppointmentStatus.BOOKED);
    Appointment checkedIn = buildAppointment(2L, generalDoctor, "B",
        LocalDate.of(2026, 12, 15), LocalTime.of(9, 0), AppointmentStatus.CHECKED_IN);
    Appointment cancelled = buildAppointment(3L, generalDoctor, "C",
        LocalDate.of(2026, 12, 15), LocalTime.of(10, 0), AppointmentStatus.CANCELLED);

    Appointment completedDoc3 = buildAppointment(4L, pediatricsDoctor, "D",
        LocalDate.of(2026, 12, 12), LocalTime.of(10, 0), AppointmentStatus.COMPLETED);
    completedDoc3.setTotalAmount(250000);
    completedDoc3.setCompletedDate(LocalDate.of(2026, 12, 12));

    Appointment completedOutside = buildAppointment(5L, doc2, "E",
        LocalDate.of(2026, 12, 5), LocalTime.of(10, 0), AppointmentStatus.COMPLETED);
    completedOutside.setTotalAmount(185000);
    completedOutside.setCompletedDate(LocalDate.of(2026, 12, 5));

    when(appointmentRepository.findAllByOrderByIdAsc())
        .thenReturn(List.of(booked, checkedIn, cancelled, completedDoc3, completedOutside));

    RevenueReportResponse report = service.getRevenueReport("2026-12-10", "2026-12-18");
    assertEquals(1, report.getCompletedCount());
    assertEquals(1, report.getCancelledCount());
    assertEquals(250000L, report.getTotalRevenue());
    assertEquals(3, report.getDoctors().size());
    // Ordered by doctor id ascending (1, 2, 3), NOT ranked by revenue
    assertEquals(1L, report.getDoctors().get(0).getDoctorId());
    assertEquals(0, report.getDoctors().get(0).getCompletedCount());
    assertEquals(1, report.getDoctors().get(0).getCancelledCount());
    assertEquals(0L, report.getDoctors().get(0).getTotalRevenue());

    assertEquals(2L, report.getDoctors().get(1).getDoctorId());
    assertEquals(0, report.getDoctors().get(1).getCompletedCount());

    assertEquals(3L, report.getDoctors().get(2).getDoctorId());
    assertEquals(1, report.getDoctors().get(2).getCompletedCount());
    assertEquals(250000L, report.getDoctors().get(2).getTotalRevenue());

    // Invalid params -> 400
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.getRevenueReport("2026-12-20", "2026-12-10")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.getRevenueReport(null, "2026-12-10")).getStatus());
  }

  @Test
  void createAppointment_stillCreatesBookedAppointment() {
    when(doctorRepository.findById(1L)).thenReturn(Optional.of(generalDoctor));
    when(appointmentRepository.findByDoctorIdAndAppointmentDateAndStartTimeAndStatusIn(
        any(), any(), any(), any())).thenReturn(List.of());
    when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

    CreateAppointmentRequest req = new CreateAppointmentRequest();
    req.setDoctorId(1L);
    req.setPatientName("  Vo Thi Hoa  ");
    req.setAppointmentDate("2026-12-23");
    req.setStartTime("11:00");

    Appointment created = service.createAppointment(req);
    assertEquals("Vo Thi Hoa", created.getPatientName());
    assertEquals(AppointmentStatus.BOOKED, created.getStatus());
    assertEquals(150000, created.getConsultationFee());
  }
}

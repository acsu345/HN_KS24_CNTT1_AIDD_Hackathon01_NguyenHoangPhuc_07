package com.clinicq.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.clinicq.dto.DoctorRevenueSummary;
import com.clinicq.dto.RevenueReportResponse;
import com.clinicq.exception.ApiException;
import com.clinicq.model.Specialty;
import com.clinicq.service.AppointmentService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportController.class)
class ReportControllerTest {
  @Autowired
  private MockMvc mockMvc;

  @MockBean
  private AppointmentService appointmentService;

  @Test
  void getRevenueReport_returnsDoctorBreakdownAnd400OnInvalidRange() throws Exception {
    RevenueReportResponse response = new RevenueReportResponse(
        "2026-12-10",
        "2026-12-18",
        4,
        1,
        1472000L,
        List.of(new DoctorRevenueSummary(1L, "Nguyen Thi Lan", Specialty.GENERAL, 0, 0, 0L)));

    when(appointmentService.getRevenueReport("2026-12-10", "2026-12-18")).thenReturn(response);
    when(appointmentService.getRevenueReport("2026-12-18", "2026-12-10"))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "from must not be after to"));

    mockMvc.perform(get("/api/reports/revenue").param("from", "2026-12-10").param("to", "2026-12-18"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedCount").value(4))
        .andExpect(jsonPath("$.cancelledCount").value(1))
        .andExpect(jsonPath("$.totalRevenue").value(1472000))
        .andExpect(jsonPath("$.doctors[0].doctorId").value(1));

    mockMvc.perform(get("/api/reports/revenue").param("from", "2026-12-18").param("to", "2026-12-10"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("from must not be after to"));
  }
}

package com.dmstore.controller;

import com.dmstore.dto.response.CalendarLeaveDayResponse;
import com.dmstore.dto.response.CalendarLeaveDmResponse;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.exception.GlobalExceptionHandler;
import com.dmstore.service.LeaveRecordService;
import com.dmstore.service.ScheduleService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CalendarLeaveControllerTest {

    private ScheduleService scheduleService;
    private LeaveRecordService leaveRecordService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        scheduleService = mock(ScheduleService.class);
        leaveRecordService = mock(LeaveRecordService.class);
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .registerModule(new SimpleModule().addSerializer(Long.class, ToStringSerializer.instance))
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ScheduleController(scheduleService, leaveRecordService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new org.springframework.http.converter.json.MappingJackson2HttpMessageConverter(mapper))
                .build();
    }

    @Test
    void calendarLeaves_delegatesMonthAndSerializesOnlyDateDmIdName() throws Exception {
        when(leaveRecordService.calendarLeaves(2026, 12)).thenReturn(List.of(
                new CalendarLeaveDayResponse(LocalDate.of(2026, 12, 31),
                        List.of(new CalendarLeaveDmResponse(301L, "小林")))));

        mockMvc.perform(get("/schedules/calendar/leaves").param("year", "2026").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].date").value("2026-12-31"))
                .andExpect(jsonPath("$.data[0].dms[0].dmId").value("301"))
                .andExpect(jsonPath("$.data[0].dms[0].dmName").value("小林"))
                .andExpect(jsonPath("$.data[0].dms[0].length()").value(2));

        verify(leaveRecordService).calendarLeaves(2026, 12);
    }

    @Test
    void calendarLeaves_invalidMonthReturnsBusinessError() throws Exception {
        when(leaveRecordService.calendarLeaves(2026, 13))
                .thenThrow(new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "月份无效"));

        mockMvc.perform(get("/schedules/calendar/leaves").param("year", "2026").param("month", "13"))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("月份无效"));
    }
}

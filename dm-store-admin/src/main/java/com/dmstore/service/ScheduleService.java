package com.dmstore.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.ActualEndRequest;
import com.dmstore.dto.request.NightPreviewRequest;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.dto.response.CharacterAvailableDmsResponse;
import com.dmstore.dto.response.NightSummaryResponse;
import com.dmstore.dto.response.ScheduleResponse;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface ScheduleService {

    ScheduleResponse create(ScheduleCreateRequest request);

    ScheduleResponse update(Long scheduleId, ScheduleCreateRequest request);

    void delete(Long scheduleId);

    void cancel(Long scheduleId);

    Page<ScheduleResponse> list(Integer page, Integer size, LocalDate startDate, LocalDate endDate, Long dmId);

    ScheduleResponse getById(Long scheduleId);

    List<ScheduleResponse> calendar(int year, int month);

    List<CharacterAvailableDmsResponse> getAvailableDms(Long scriptId, LocalDate scheduleDate,
                                                         LocalTime startTime, LocalDate endDate,
                                                         LocalTime endTime, Long excludeScheduleId);

    NightSummaryResponse previewNight(NightPreviewRequest request);

    ScheduleResponse updateActualEnd(Long scheduleId, ActualEndRequest request);
}

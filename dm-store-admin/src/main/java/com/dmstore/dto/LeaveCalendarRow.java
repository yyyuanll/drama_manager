package com.dmstore.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/** 排班日历月度请假查询行 */
@Data
public class LeaveCalendarRow {
    private Long dmId;
    private String dmName;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalTime startTime;
    private LocalTime endTime;
}

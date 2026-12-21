package com.dmstore.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/** 排班日历某一天的请假 DM 名单 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CalendarLeaveDayResponse {
    private LocalDate date;
    private List<CalendarLeaveDmResponse> dms;
}

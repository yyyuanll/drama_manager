package com.dmstore.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 日历当天请假的 DM 身份信息（仅 ID 与姓名） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CalendarLeaveDmResponse {
    private Long dmId;
    private String dmName;
}

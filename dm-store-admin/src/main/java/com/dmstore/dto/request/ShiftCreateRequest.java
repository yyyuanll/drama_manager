package com.dmstore.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class ShiftCreateRequest {

    @NotNull(message = "DM不能为空")
    private Long dmId;

    @NotNull(message = "排班日期不能为空")
    private LocalDate shiftDate;

    /** 班次类型: 1=早班, 2=中班, 3=晚班, 4=通宵班, 5=机动班 */
    @NotNull(message = "班次类型不能为空")
    @Min(value = 1, message = "班次类型范围为1-5")
    @Max(value = 5, message = "班次类型范围为1-5")
    private Integer shiftType;

    @NotNull(message = "开始时间不能为空")
    private LocalTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalTime endTime;
}

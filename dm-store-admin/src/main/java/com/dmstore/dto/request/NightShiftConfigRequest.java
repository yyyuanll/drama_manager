package com.dmstore.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalTime;

@Data
public class NightShiftConfigRequest {

    @NotNull(message = "第一档开始时间不能为空")
    private LocalTime tier1Start;

    @NotNull(message = "第一档结束时间不能为空")
    private LocalTime tier1End;

    @NotNull(message = "第一档金额不能为空")
    private BigDecimal tier1Amount;

    @NotNull(message = "第二档开始时间不能为空")
    private LocalTime tier2Start;

    @NotNull(message = "第二档结束时间不能为空")
    private LocalTime tier2End;

    @NotNull(message = "第二档金额不能为空")
    private BigDecimal tier2Amount;

    @NotNull(message = "第三档开始时间不能为空")
    private LocalTime tier3Start;

    @NotNull(message = "第三档结束时间不能为空")
    private LocalTime tier3End;

    @NotNull(message = "第三档金额不能为空")
    private BigDecimal tier3Amount;

    private String remark;
}

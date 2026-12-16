package com.dmstore.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalTime;

/** 单个修仙档位（起算点 + 该档全场金额；不再要求结束时间） */
@Data
public class NightTierRequest {

    @NotNull(message = "档号不能为空")
    private Integer tierNo;

    @NotNull(message = "起算日偏移不能为空")
    private Integer dayOffset;

    @NotNull(message = "起算时间不能为空")
    private LocalTime startTime;

    @NotNull(message = "该档金额不能为空")
    @DecimalMin(value = "0.00", message = "金额不能为负数")
    @Digits(integer = 8, fraction = 2, message = "金额最多两位小数")
    private BigDecimal amount;
}

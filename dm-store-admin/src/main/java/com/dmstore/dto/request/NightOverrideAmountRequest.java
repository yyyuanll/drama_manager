package com.dmstore.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/** 特殊日单档覆盖金额；0 表示明确不发 */
@Data
public class NightOverrideAmountRequest {

    @NotNull(message = "档号不能为空")
    private Integer tierNo;

    @NotNull(message = "覆盖金额不能为空")
    @DecimalMin(value = "0.00", message = "金额不能为负数")
    @Digits(integer = 8, fraction = 2, message = "金额最多两位小数")
    private BigDecimal amount;
}

package com.dmstore.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdjustmentRequest {

    private Long payslipId;

    @NotNull(message = "调整金额不能为空")
    private BigDecimal amount;

    @NotBlank(message = "调整原因不能为空")
    private String reason;
}

package com.dmstore.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class MemberRechargeRequest {
    private Long memberId;

    @NotNull(message = "充值金额不能为空")
    @DecimalMin(value = "0.01", message = "充值金额必须大于0")
    private BigDecimal amount;

    @NotNull(message = "支付方式不能为空")
    @Min(value = 1, message = "支付方式范围1-6")
    @Max(value = 6, message = "支付方式范围1-6")
    private Integer paymentMethod;

    private String remark;
}

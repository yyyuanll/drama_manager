package com.dmstore.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class MemberDeductRequest {

    private Long memberId;

    @NotNull(message = "扣费金额不能为空")
    @DecimalMin(value = "0.01", message = "扣费金额必须大于0")
    private BigDecimal amount;

    /** 支付方式：1现金 2微信 3支付宝 4银行卡 5余额 6其他；不传默认5（余额） */
    private Integer paymentMethod;

    private String remark;
}

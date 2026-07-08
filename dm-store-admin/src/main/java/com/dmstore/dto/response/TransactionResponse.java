package com.dmstore.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TransactionResponse {
    private Long recordId;
    private Long memberId;
    private String memberName;
    private Integer transType;
    private BigDecimal amount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private Integer paymentMethod;
    private Integer bizType;
    private String remark;
    private String operatorName;
    private LocalDateTime createdAt;
}

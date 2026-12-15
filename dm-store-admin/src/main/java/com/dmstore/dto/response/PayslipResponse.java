package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PayslipResponse {

    private Long payslipId;
    private Long dmId;
    private String dmName;
    private Long storeId;
    private String yearMonth;
    private Integer workDays;
    private Integer sessionCount;
    private Integer nightShiftCount;
    private String totalBasePay;
    private String totalRolePay;
    private String totalNightExtra;
    private String totalSeniorityBonus;
    private String totalAdjustment;
    private String totalAmount;
    private Integer status;
    private String statusText;
    private Integer rowVersion;
    private LocalDateTime calculatedAt;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private LocalDateTime paidAt;
    private String remark;
    private LocalDateTime createdAt;
}

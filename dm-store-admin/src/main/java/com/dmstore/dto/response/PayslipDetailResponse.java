package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Data
public class PayslipDetailResponse {

    private Long payslipId;
    private Long dmId;
    private String dmName;
    private Integer employmentType;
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

    private List<PayslipDetailItem> details;
    private List<PayslipAdjustmentItem> adjustments;

    @Data
    public static class PayslipDetailItem {
        private Long detailId;
        private Long scheduleId;
        private Integer detailType;
        private String amount;
        private String description;
        private Long assignmentId;
        private Long scriptId;
        private Long characterId;
        private String characterName;
        private Integer roleType;
        private String roleTypeName;
        private String scriptName;
        private String scheduleDate;
        private LocalDate date;
        private LocalTime startTime;
        private LocalTime endTime;
        private LocalDateTime startsAt;
        private LocalDateTime endsAt;
        private LocalDateTime actualEndAt;
        private String roomName;
        private Integer isNightShift;
        private String nightShiftHours;
        private Integer nightTier;
        private String nightPoolAmount;
        private Integer recipientCount;
    }

    @Data
    public static class PayslipAdjustmentItem {
        private Long adjustmentId;
        private String amount;
        private String reason;
        private Long approvedBy;
        private LocalDateTime createdAt;
    }
}

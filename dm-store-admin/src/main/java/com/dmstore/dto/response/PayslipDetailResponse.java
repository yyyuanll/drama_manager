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
    private Integer nightShiftCount;
    private String totalBasePay;
    private String totalLeadPay;
    private String totalSupportPay;
    private String totalCameoPay;
    private String totalNightExtra;
    private String totalSeniorityBonus;
    private String totalAdjustment;
    private String totalAmount;
    private Integer status;
    private String statusText;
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
        /** 关联排班的剧本名 */
        private String scriptName;
        /** 角色类型 1主角 2配角 3客串（由 detailType 反推；base/seniority 无） */
        private Integer roleType;
        private String roleTypeName;
        private Integer isNightShift;
        /** 修仙时长（小时，保留1位）；非修仙场为 null */
        private String nightShiftHours;
        private LocalDate scheduleDate;
        private LocalTime startTime;
        private LocalTime endTime;
        private String roomName;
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

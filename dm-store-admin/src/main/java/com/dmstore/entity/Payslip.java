package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("payslip")
public class Payslip {
    @TableId(type = IdType.ASSIGN_ID)
    private Long payslipId;
    private Long dmId;
    private Long storeId;
    @TableField("`year_month`")
    private String yearMonth;
    private Integer workDays;
    private Integer nightShiftCount;
    private Integer totalBasePay;
    private Integer totalLeadPay;
    private Integer totalSupportPay;
    private Integer totalCameoPay;
    private Integer totalNightExtra;
    private Integer totalSeniorityBonus;
    private Integer totalAdjustment;
    private Integer totalAmount;
    private Integer status;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private LocalDateTime paidAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}

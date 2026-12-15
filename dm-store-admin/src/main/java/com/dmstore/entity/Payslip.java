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
    private Integer sessionCount;
    private Integer nightShiftCount;
    private Long totalBasePay;
    private Long totalRolePay;
    private Long totalNightExtra;
    private Long totalSeniorityBonus;
    private Long totalAdjustment;
    private Long totalAmount;
    private Integer status;
    private LocalDateTime calculatedAt;
    private Integer rowVersion;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private LocalDateTime paidAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}

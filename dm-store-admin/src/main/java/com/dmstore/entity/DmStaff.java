package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("dm_staff")
public class DmStaff {
    @TableId(type = IdType.ASSIGN_ID)
    private Long dmId;
    private Long storeId;
    private String name;
    private String phone;
    private Integer employmentType;
    private Integer dailyBasePay;
    private Integer hourlyBasePay;
    private Integer defaultLeadPay;
    private Integer defaultSupportPay;
    private Integer defaultCameoPay;
    private Integer seniorityMonths;
    private Integer seniorityBonus;
    private String avatarUrl;
    private String intro;
    private Integer status;
    private LocalDate joinedAt;
    private LocalDate leftAt;
    private Integer rowVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}

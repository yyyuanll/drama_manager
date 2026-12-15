package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 排班实体。
 * 注意：starts_at / ends_at / room_key 为数据库生成列，不在此声明为可写字段。
 */
@Data
@TableName("schedule")
public class Schedule {
    @TableId(type = IdType.ASSIGN_ID)
    private Long scheduleId;
    private Long storeId;
    private Long scriptId;
    private LocalDate scheduleDate;
    private LocalTime startTime;
    private LocalDate endDate;
    private LocalTime endTime;
    private LocalDateTime actualEndAt;
    private Integer playerCount;
    private String roomName;
    private String scriptNameSnapshot;
    private String nightRuleSnapshot;
    private Integer isNightShift;
    private Integer nightTier;
    private Integer nightPoolCents;
    private Integer nightRecipientCount;
    private Integer nightExtra;
    private Integer status;
    private String remark;
    private Integer rowVersion;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;

    public LocalDateTime startsAt() {
        return scheduleDate != null && startTime != null ? LocalDateTime.of(scheduleDate, startTime) : null;
    }

    public LocalDateTime endsAt() {
        return endDate != null && endTime != null ? LocalDateTime.of(endDate, endTime) : null;
    }
}

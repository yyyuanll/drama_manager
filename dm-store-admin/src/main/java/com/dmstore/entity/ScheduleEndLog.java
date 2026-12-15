package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("schedule_end_log")
public class ScheduleEndLog {
    @TableId(type = IdType.ASSIGN_ID)
    private Long logId;
    private Long storeId;
    private Long scheduleId;
    private Long operatorId;
    private LocalDateTime oldActualEnd;
    private LocalDateTime newActualEnd;
    private Integer oldExtra;
    private Integer newExtra;
    private String reason;
    private LocalDateTime createdAt;
}

package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("schedule_character_assignment")
public class ScheduleCharacterAssignment {
    @TableId(type = IdType.ASSIGN_ID)
    private Long assignmentId;
    private Long scheduleId;
    private Long characterId;
    private Long dmId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}

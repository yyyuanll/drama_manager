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
    private Long storeId;
    private Long scheduleId;
    private Long scriptId;
    private Long characterId;
    private Long dmId;
    private String characterNameSnapshot;
    private Integer roleTypeSnapshot;
    private Integer payCentsSnapshot;
    private Boolean nightEligibleSnapshot;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}

package com.dmstore.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 进行中/未来排班的角色分配行（技能删除保护校验用） */
@Data
public class ScheduleAssignmentRow {
    private Long scheduleId;
    private Long characterId;
    private Integer roleTypeSnapshot;
    private String characterNameSnapshot;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
}

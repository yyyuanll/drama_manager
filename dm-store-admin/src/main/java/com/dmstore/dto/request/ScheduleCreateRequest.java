package com.dmstore.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Data
public class ScheduleCreateRequest {

    @NotNull(message = "剧本不能为空")
    private Long scriptId;

    @NotNull(message = "剧本版本不能为空")
    private Long scriptVersion;

    @NotNull(message = "开场日期不能为空")
    private LocalDate scheduleDate;

    @NotNull(message = "开始时间不能为空")
    private LocalTime startTime;

    @NotNull(message = "结束日期不能为空")
    private LocalDate endDate;

    @NotNull(message = "结束时间不能为空")
    private LocalTime endTime;

    @NotNull(message = "玩家人数不能为空")
    private Integer playerCount;

    private String roomName;

    private String remark;

    /** 更新时携带的排班版本号 */
    private Integer rowVersion;

    @NotEmpty(message = "角色分配不能为空")
    private List<@Valid CharacterAssignmentItem> characterAssignments;
}

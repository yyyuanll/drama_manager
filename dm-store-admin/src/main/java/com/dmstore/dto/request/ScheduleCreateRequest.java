package com.dmstore.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Data
public class ScheduleCreateRequest {

    @NotNull(message = "剧本不能为空")
    private Long scriptId;

    @NotNull(message = "排班日期不能为空")
    private LocalDate scheduleDate;

    @NotNull(message = "开始时间不能为空")
    private LocalTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalTime endTime;

    @NotNull(message = "玩家人数不能为空")
    private Integer playerCount;

    /** 主带DM ID（如果提供 characterAssignments 则由此推导） */
    private Long leadDmId;

    /** 辅带DM ID列表 */
    private List<Long> supportDmIds;

    /** 串场DM ID列表 */
    private List<Long> cameoDmIds;

    /** 角色-DM分配列表（主角必须全部分配）。提供后 leadDmId/supportDmIds/cameoDmIds 将由此推导 */
    private List<CharacterAssignmentItem> characterAssignments;

    /** 房间名称 */
    private String roomName;

    /** 是否修仙局(跨夜): 0=否, 1=是 */
    private Integer isNightShift;

    /** 备注 */
    private String remark;
}

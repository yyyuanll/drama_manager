package com.dmstore.dto.request;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class NightPreviewRequest extends ScheduleCreateRequest {
    /** 编辑场景传当前排班 ID，服务器优先使用原场次规则快照 */
    private Long scheduleId;
    /** 预览实际结束时间（可选） */
    private LocalDateTime actualEndAt;
}

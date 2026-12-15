package com.dmstore.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ActualEndRequest {

    /** 实际结束时间；显式传 null 表示撤回误录并恢复预计值 */
    private LocalDateTime actualEndAt;

    @NotNull(message = "排班版本不能为空")
    private Integer rowVersion;

    @NotBlank(message = "核对原因不能为空")
    private String reason;
}

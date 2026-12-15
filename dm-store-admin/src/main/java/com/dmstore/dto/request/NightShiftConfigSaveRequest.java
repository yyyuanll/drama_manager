package com.dmstore.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class NightShiftConfigSaveRequest {

    @NotNull(message = "剧本版本不能为空")
    private Integer rowVersion;

    @NotNull(message = "修仙规则不能为空")
    @Valid
    private NightShiftConfigRequest nightConfig;
}

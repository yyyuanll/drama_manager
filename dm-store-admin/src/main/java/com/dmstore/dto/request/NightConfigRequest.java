package com.dmstore.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 剧本修仙档位配置（1~3 档） */
@Data
public class NightConfigRequest {

    @NotEmpty(message = "修仙档位不能为空")
    @Size(max = 3, message = "最多三档")
    private List<@Valid @NotNull(message = "档位不能为空") NightTierRequest> tiers;
}

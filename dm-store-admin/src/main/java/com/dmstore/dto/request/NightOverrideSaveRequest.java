package com.dmstore.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/** 整日替换某剧本开场日的特殊日覆盖；空数组表示撤销该日全部覆盖 */
@Data
public class NightOverrideSaveRequest {

    @NotNull(message = "剧本版本不能为空")
    private Integer rowVersion;

    private List<@Valid NightOverrideAmountRequest> amounts;
}

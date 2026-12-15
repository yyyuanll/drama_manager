package com.dmstore.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class NightShiftOverrideRequest {

    @NotNull(message = "覆盖日期不能为空")
    private LocalDate overrideDate;

    @NotNull(message = "覆盖类型不能为空")
    @Min(value = 1, message = "覆盖类型无效")
    @Max(value = 3, message = "覆盖类型无效")
    private Integer overrideType;

    /** null 表示沿用本剧本平日该档金额；0.00 表示明确不发 */
    private BigDecimal tier1Amount;

    private BigDecimal tier2Amount;

    private BigDecimal tier3Amount;

    private String description;

    @NotNull(message = "剧本版本不能为空")
    private Integer rowVersion;
}

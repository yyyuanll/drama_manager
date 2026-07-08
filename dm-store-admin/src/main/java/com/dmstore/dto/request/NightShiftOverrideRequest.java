package com.dmstore.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class NightShiftOverrideRequest {

    @NotNull(message = "覆盖日期不能为空")
    private LocalDate overrideDate;

    @NotNull(message = "覆盖类型不能为空")
    private Integer overrideType;

    private BigDecimal tier1Amount;

    private BigDecimal tier2Amount;

    private BigDecimal tier3Amount;

    private String description;
}

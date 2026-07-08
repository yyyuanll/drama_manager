package com.dmstore.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 阶梯底薪配置保存请求：整体替换门店的所有档位。
 */
@Data
public class TieredBasePayConfigRequest {

    @NotEmpty(message = "至少配置一档底薪")
    @Valid
    private List<TierItem> tiers;

    @Data
    public static class TierItem {
        @NotNull(message = "最少场次不能为空")
        private Integer minSessions;

        /** 底薪金额（元） */
        @NotNull(message = "底薪金额不能为空")
        private BigDecimal basePay;

        private String remark;
    }
}

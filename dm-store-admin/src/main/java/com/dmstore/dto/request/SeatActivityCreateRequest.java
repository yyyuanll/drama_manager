package com.dmstore.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class SeatActivityCreateRequest {
    @NotBlank(message = "活动名称不能为空")
    private String name;

    @NotNull(message = "活动类型不能为空")
    private Integer activityType;

    @NotNull(message = "开始日期不能为空")
    private LocalDate startDate;

    @NotNull(message = "结束日期不能为空")
    private LocalDate endDate;

    private String description;

    @NotEmpty(message = "活动规则不能为空")
    @Valid
    private List<RuleItem> rules;

    @Data
    public static class RuleItem {
        @NotNull(message = "会员等级不能为空")
        private Integer memberLevel;

        @NotNull(message = "赠送数量不能为空")
        private Integer grantCount;
    }
}

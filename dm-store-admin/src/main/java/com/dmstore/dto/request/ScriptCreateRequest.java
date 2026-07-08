package com.dmstore.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class ScriptCreateRequest {

    @NotBlank(message = "剧本名称不能为空")
    private String name;

    @NotNull(message = "剧本类型不能为空")
    private Integer type;

    @NotNull(message = "难度不能为空")
    @Min(value = 1, message = "难度最小值为1")
    @Max(value = 5, message = "难度最大值为5")
    private Integer difficulty;

    @NotNull(message = "时长不能为空")
    private BigDecimal durationHours;

    @NotNull(message = "最小玩家人数不能为空")
    @Min(value = 1, message = "最小玩家人数至少为1")
    private Integer playerMin;

    @NotNull(message = "最大玩家人数不能为空")
    private Integer playerMax;

    @Min(value = 0, message = "主持人人数不能为负数")
    private Integer leadCount;

    @Min(value = 0, message = "辅助人数不能为负数")
    private Integer supportCount;

    @Min(value = 0, message = "客串人数不能为负数")
    private Integer cameoCount;

    private BigDecimal leadPay;

    private BigDecimal supportPay;

    private BigDecimal cameoPay;

    private BigDecimal purchaseCost;

    private Boolean isExclusive;

    private String coverUrl;

    private String publisher;

    private String author;

    private String description;

    /** 角色列表（可选，提供后 leadCount/supportCount/cameoCount 将由此推导） */
    private List<CharacterItem> characters;
}

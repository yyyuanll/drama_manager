package com.dmstore.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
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

    @DecimalMin(value = "0.00", message = "采购成本不能为负数")
    @Digits(integer = 8, fraction = 2, message = "采购成本最多两位小数")
    private BigDecimal purchaseCost;

    private Boolean isExclusive;

    private String coverUrl;

    private String publisher;

    private String author;

    private String description;

    /** 更新时携带的剧本版本号 */
    private Integer rowVersion;

    /** 角色列表：新建必填非空；更新省略=不改角色，显式空数组拒绝 */
    private List<@Valid CharacterItem> characters;

    /** 修仙规则：新建必填；更新省略=不改 */
    @Valid
    private NightShiftConfigRequest nightConfig;
}

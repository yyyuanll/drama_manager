package com.dmstore.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 批量新增具体角色技能项 */
@Data
public class DmSkillBatchItem {

    @NotNull(message = "剧本不能为空")
    private Long refId;

    @NotNull(message = "角色不能为空")
    private Long characterId;

    @NotNull(message = "熟练度不能为空")
    @Min(value = 1, message = "熟练度范围为1-4")
    @Max(value = 4, message = "熟练度范围为1-4")
    private Integer proficiency;
}

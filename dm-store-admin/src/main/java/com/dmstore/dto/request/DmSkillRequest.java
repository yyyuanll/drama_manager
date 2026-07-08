package com.dmstore.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DmSkillRequest {

    /** 技能类型: 1=剧本类型, 2=具体剧本, 3=具体角色 */
    @NotNull(message = "技能类型不能为空")
    @Min(value = 1, message = "技能类型值无效")
    @Max(value = 3, message = "技能类型值无效")
    private Integer skillType;

    /** 关联ID: skillType=1时可为null, skillType=2/3时为scriptId */
    private Long refId;

    /** 关联名称 */
    private String refName;

    /** 角色ID（skillType=3时必填） */
    private Long characterId;

    /** 熟练度: 1-4 */
    @NotNull(message = "熟练度不能为空")
    @Min(value = 1, message = "熟练度范围为1-4")
    @Max(value = 4, message = "熟练度范围为1-4")
    private Integer proficiency;
}

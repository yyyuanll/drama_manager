package com.dmstore.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/** 一个剧本的一组角色技能（新增/编辑 DM 时维护） */
@Data
public class ScriptSkillGroupRequest {

    @NotNull(message = "剧本不能为空")
    private Long scriptId;

    @NotEmpty(message = "至少选择一个角色")
    private List<@NotNull(message = "角色不能为空") Long> characterIds;
}

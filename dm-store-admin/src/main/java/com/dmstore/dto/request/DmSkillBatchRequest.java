package com.dmstore.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/** 批量新增具体角色技能（仅新增显式提交项，不在请求中的技能不动） */
@Data
public class DmSkillBatchRequest {

    @NotNull(message = "版本号不能为空")
    private Integer rowVersion;

    @NotEmpty(message = "技能批次不能为空")
    private List<@Valid DmSkillBatchItem> items;
}

package com.dmstore.dto.response;

import lombok.Data;

import java.util.List;

@Data
public class ScriptSkillGroupResponse {
    private Long scriptId;
    private String scriptName;
    private List<Long> characterIds;
    private List<ScriptSkillCharacterResponse> characters;
}

package com.dmstore.dto.response;

import lombok.Data;

@Data
public class ScriptSkillCharacterResponse {
    private Long characterId;
    private String name;
    private Integer roleType;
    private Integer proficiency;
}

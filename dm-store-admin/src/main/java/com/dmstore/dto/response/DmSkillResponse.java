package com.dmstore.dto.response;

import com.dmstore.entity.DmSkill;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DmSkillResponse {

    private Long skillId;
    private Long dmId;
    private Integer skillType;
    private Long refId;
    private String refName;
    private Integer proficiency;
    private Long characterId;
    private String scriptName;
    private LocalDateTime createdAt;

    public static DmSkillResponse from(DmSkill skill) {
        DmSkillResponse rsp = new DmSkillResponse();
        rsp.setSkillId(skill.getSkillId());
        rsp.setDmId(skill.getDmId());
        rsp.setSkillType(skill.getSkillType());
        rsp.setRefId(skill.getRefId());
        rsp.setRefName(skill.getRefName());
        rsp.setProficiency(skill.getProficiency());
        rsp.setCharacterId(skill.getCharacterId());
        rsp.setCreatedAt(skill.getCreatedAt());
        return rsp;
    }
}

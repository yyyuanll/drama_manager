package com.dmstore.dto.response;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class DmStaffDetailResponse extends DmStaffResponse {

    /** 技能列表 */
    private List<DmSkillResponse> skills;
}

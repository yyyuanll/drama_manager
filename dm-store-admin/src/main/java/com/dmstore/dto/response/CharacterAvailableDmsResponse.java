package com.dmstore.dto.response;

import lombok.Data;

import java.util.List;

@Data
public class CharacterAvailableDmsResponse {
    private Long characterId;
    private String characterName;
    private Integer roleType;
    private String rolePay;
    private Boolean nightEligible;
    /** NO_SKILL=无人会此角色 / NO_AVAILABLE_DM=会的人当前均不可用 */
    private String reasonCode;
    private List<AvailableDmResponse> availableDms;
}

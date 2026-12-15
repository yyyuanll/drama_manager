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
    private List<AvailableDmResponse> availableDms;
}

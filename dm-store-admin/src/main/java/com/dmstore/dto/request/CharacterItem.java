package com.dmstore.dto.request;

import lombok.Data;

import java.util.Map;

@Data
public class CharacterItem {
    private Long characterId;
    private String name;
    private Integer roleType;
    private Integer sortOrder;
    private Map<String, Object> attrs;
}

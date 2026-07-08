package com.dmstore.dto.response;

import lombok.Data;

import java.util.Map;

@Data
public class CharacterResponse {
    private Long characterId;
    private Long scriptId;
    private String name;
    private Integer roleType;
    private String roleTypeName;
    private Integer sortOrder;
    private Map<String, Object> attrs;
}

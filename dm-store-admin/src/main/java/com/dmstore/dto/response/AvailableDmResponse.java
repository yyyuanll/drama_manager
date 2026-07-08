package com.dmstore.dto.response;

import lombok.Data;

@Data
public class AvailableDmResponse {
    private Long dmId;
    private String dmName;
    private Integer proficiency;
    private boolean hasConflict;
}

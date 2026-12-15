package com.dmstore.dto.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class AvailableDmResponse {
    private Long dmId;
    private String dmName;
    private Integer proficiency;
    private boolean available = true;
    private List<String> unavailableReasons = new ArrayList<>();
    private boolean hasConflict;

    public void addReason(String reason) {
        if (!unavailableReasons.contains(reason)) {
            unavailableReasons.add(reason);
        }
        available = false;
        hasConflict = true;
    }
}

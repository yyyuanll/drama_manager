package com.dmstore.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConflictRow {
    private Long scheduleId;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private Long dmId;
    private String roomName;
}

package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Data
public class ScheduleResponse {

    private Long scheduleId;
    private Long storeId;
    private Long scriptId;
    private String scriptName;
    private String scriptNameSnapshot;
    private LocalDate scheduleDate;
    private LocalTime startTime;
    private LocalDate endDate;
    private LocalTime endTime;
    private LocalDateTime actualEndAt;
    private Integer playerCount;
    private String roomName;
    private Integer isNightShift;
    private Integer nightTier;
    private String nightExtra;
    private Integer status;
    private String statusName;
    private String remark;
    private Integer rowVersion;
    private Long createdBy;
    private NightSummaryResponse nightSummary;
    private List<CharacterAssignmentDetail> characterAssignments;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Data
    public static class CharacterAssignmentDetail {
        private Long assignmentId;
        private Long characterId;
        private String characterName;
        private Integer roleType;
        private Long dmId;
        private String dmName;
        private Boolean nightEligible;
    }
}

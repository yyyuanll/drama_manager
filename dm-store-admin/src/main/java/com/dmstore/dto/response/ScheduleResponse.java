package com.dmstore.dto.response;

import com.dmstore.util.MoneyUtil;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Data
public class ScheduleResponse {

    private Long scheduleId;
    private Long storeId;
    private Long scriptId;
    private String scriptName;
    private LocalDate scheduleDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer playerCount;
    private Long leadDmId;
    private String leadDmName;
    private List<String> supportDmNames;
    private List<String> cameoDmNames;
    private String roomName;
    private Integer isNightShift;
    private String nightExtra;
    private LocalTime actualEndTime;
    private Integer status;
    private String statusName;
    private String remark;
    private Long createdBy;
    private List<CharacterAssignmentDetail> characterAssignments;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 将逗号分隔的ID字符串转为Long列表 */
    public static List<Long> parseIdList(String ids) {
        if (ids == null || ids.isBlank()) {
            return new ArrayList<>();
        }
        return Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::valueOf)
                .collect(Collectors.toList());
    }

    /** 将Long列表转为逗号分隔的字符串 */
    public static String toIdString(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return "";
        }
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    /**
     * Format night extra from cents to yuan string.
     * Returns empty string if null or zero.
     */
    public static String formatNightExtra(Integer nightExtra) {
        if (nightExtra == null || nightExtra == 0) {
            return "0";
        }
        return MoneyUtil.centsToYuanStr(nightExtra);
    }

    @Data
    public static class CharacterAssignmentDetail {
        private Long characterId;
        private String characterName;
        private Integer roleType;
        private Long dmId;
        private String dmName;
    }
}

package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class SeatActivityResponse {
    private Long activityId;
    private Long storeId;
    private String name;
    private Integer activityType;
    private LocalDate startDate;
    private LocalDate endDate;
    private String description;
    private Integer status;
    private List<RuleItem> rules;
    private String createdByName;
    private LocalDateTime createdAt;

    @Data
    public static class RuleItem {
        private Long ruleId;
        private Integer memberLevel;
        private Integer grantCount;
    }
}

package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class NightSummaryResponse {
    /** ESTIMATED / ACTUAL */
    private String timeSource;
    private LocalDateTime actualEndAt;
    private LocalDateTime effectiveEndAt;
    private Integer tier;
    private String poolAmount;
    private Integer recipientCount;
    private String distributedAmount;
    private List<NightShare> shares;
    private List<String> hints;

    @Data
    public static class NightShare {
        private Long dmId;
        private String dmName;
        private String amount;
    }
}

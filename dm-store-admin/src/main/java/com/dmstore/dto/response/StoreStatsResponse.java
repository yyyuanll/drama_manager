package com.dmstore.dto.response;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class StoreStatsResponse {

    private Long totalMembers;
    private String totalRevenue;
    private Long totalSessions;
    private Long activeScripts;
    private List<Map<String, String>> monthlyRevenue;
}

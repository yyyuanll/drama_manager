package com.dmstore.dto.response;

import lombok.Data;

@Data
public class MonthlySummaryResponse {

    private String yearMonth;
    private String totalRevenue;
    private String totalExpense;
    private String totalPayroll;
    private String profit;
    private Long sessionCount;
    private Long newMemberCount;
}

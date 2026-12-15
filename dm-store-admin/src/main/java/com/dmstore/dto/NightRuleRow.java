package com.dmstore.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class NightRuleRow {
    private Long configId;
    private Long storeId;
    private Long scriptId;
    private Long overrideId;
    private LocalDate overrideDate;
    private LocalTime tier1Start;
    private LocalTime tier1End;
    private Integer fee1;
    private LocalTime tier2Start;
    private LocalTime tier2End;
    private Integer fee2;
    private LocalTime tier3Start;
    private LocalTime tier3End;
    private Integer fee3;
}

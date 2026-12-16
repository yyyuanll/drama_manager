package com.dmstore.dto;

import lombok.Data;

import java.time.LocalTime;

/** 某场次有效档位取价行（基础价 + 开场日覆盖价合并） */
@Data
public class NightTierRow {
    private Integer tierNo;
    private Integer dayOffset;
    private LocalTime startTime;
    private Integer baseCents;
    private Integer overrideCents;
    private Integer effectiveCents;
}

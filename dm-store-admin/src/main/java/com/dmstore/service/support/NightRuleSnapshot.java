package com.dmstore.service.support;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** 排班锁定的修仙规则快照（包含三档时段与有效金额） */
@Data
public class NightRuleSnapshot {
    private Long scriptId;
    private Long scriptVersion;
    private LocalDate openDate;
    private Long configId;
    private Long overrideId;
    private List<Tier> tiers = new ArrayList<>();

    @Data
    public static class Tier {
        private Integer tier;
        private LocalTime start;
        private LocalTime end;
        private Integer feeCents;
        private Integer startSec;
        private Integer endSec;
    }
}

package com.dmstore.service.support;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 排班锁定的修仙规则快照（保存全部 1~3 档的起算点、基础价、特殊日价与合并价）。
 * 换剧本或改开场日期才重新取规则；改预计结束/核对实际时间仍按本快照匹配。
 */
@Data
public class NightRuleSnapshot {
    private Long scriptId;
    private Long scriptVersion;
    private LocalDate openDate;
    private List<Tier> tiers = new ArrayList<>();

    @Data
    public static class Tier {
        private Integer tierNo;
        private Integer dayOffset;
        private LocalTime startTime;
        private Integer baseCents;
        /** null 表示该档无特殊日覆盖，沿用基础价 */
        private Integer overrideCents;
        private Integer effectiveCents;
    }
}

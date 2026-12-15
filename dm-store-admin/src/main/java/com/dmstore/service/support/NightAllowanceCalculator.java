package com.dmstore.service.support;

import com.dmstore.dto.NightRuleRow;
import com.dmstore.dto.request.NightShiftConfigRequest;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.util.MoneyUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * 修仙补贴纯计算器：预览 / 保存 / 更正 / 重算共用。
 * 不访问数据库，不含任何时区或当前时间依赖。
 */
@Component
public class NightAllowanceCalculator {

    private static final int DAY_END = 86399;

    private final ObjectMapper mapper;

    public NightAllowanceCalculator() {
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    /** 严格转换元 -> 分，失败抛出字段校验错误 */
    public int toCentsStrict(BigDecimal yuan) {
        try {
            return MoneyUtil.yuanToCentsStrict(yuan);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), e.getMessage());
        }
    }

    /** 校验三档时段：起止不可相同，任意两档（含跨午夜拆分与端点）不可相交 */
    public void validateTimes(LocalTime s1, LocalTime e1, LocalTime s2, LocalTime e2,
                              LocalTime s3, LocalTime e3) {
        List<LocalTime[]> times = List.of(
                new LocalTime[]{s1, e1}, new LocalTime[]{s2, e2}, new LocalTime[]{s3, e3});
        List<List<int[]>> tierSegments = new ArrayList<>();
        for (int i = 0; i < times.size(); i++) {
            LocalTime s = times.get(i)[0];
            LocalTime e = times.get(i)[1];
            if (s == null || e == null) {
                throw new BusinessException(ErrorCode.NIGHT_RULE_INVALID.getCode(),
                        "第" + (i + 1) + "档开始/结束时间不能为空");
            }
            if (s.equals(e)) {
                throw new BusinessException(ErrorCode.NIGHT_RULE_INVALID.getCode(),
                        "第" + (i + 1) + "档开始与结束时间不能相同");
            }
            tierSegments.add(segments(s, e));
        }
        for (int i = 0; i < tierSegments.size(); i++) {
            for (int j = i + 1; j < tierSegments.size(); j++) {
                for (int[] a : tierSegments.get(i)) {
                    for (int[] b : tierSegments.get(j)) {
                        if (a[0] <= b[1] && b[0] <= a[1]) {
                            throw new BusinessException(ErrorCode.NIGHT_RULE_INVALID.getCode(),
                                    "第" + (i + 1) + "档与第" + (j + 1) + "档时段重叠");
                        }
                    }
                }
            }
        }
    }

    private List<int[]> segments(LocalTime start, LocalTime end) {
        int s = start.toSecondOfDay();
        int e = end.toSecondOfDay();
        List<int[]> list = new ArrayList<>();
        if (s < e) {
            list.add(new int[]{s, e});
        } else {
            list.add(new int[]{s, DAY_END});
            list.add(new int[]{0, e});
        }
        return list;
    }

    /** 校验并严格转换为分（三档） */
    public int[] validateConfigAndConvert(NightShiftConfigRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.NIGHT_RULE_INVALID.getCode(), "修仙规则不能为空");
        }
        validateTimes(req.getTier1Start(), req.getTier1End(),
                req.getTier2Start(), req.getTier2End(),
                req.getTier3Start(), req.getTier3End());
        return new int[]{
                toCentsStrict(req.getTier1Amount()),
                toCentsStrict(req.getTier2Amount()),
                toCentsStrict(req.getTier3Amount())
        };
    }

    /** 由运行时取价结果构建锁定快照（保存全部三档，fee 为覆盖合并后的有效金额） */
    public NightRuleSnapshot buildSnapshot(NightRuleRow row, long scriptVersion, LocalDate openDate) {
        NightRuleSnapshot snap = new NightRuleSnapshot();
        snap.setScriptId(row.getScriptId());
        snap.setScriptVersion(scriptVersion);
        snap.setOpenDate(openDate);
        snap.setConfigId(row.getConfigId());
        snap.setOverrideId(row.getOverrideId());
        snap.setTiers(List.of(
                tier(1, row.getTier1Start(), row.getTier1End(), row.getFee1()),
                tier(2, row.getTier2Start(), row.getTier2End(), row.getFee2()),
                tier(3, row.getTier3Start(), row.getTier3End(), row.getFee3())
        ));
        return snap;
    }

    private NightRuleSnapshot.Tier tier(int idx, LocalTime start, LocalTime end, Integer fee) {
        NightRuleSnapshot.Tier t = new NightRuleSnapshot.Tier();
        t.setTier(idx);
        t.setStart(start);
        t.setEnd(end);
        t.setStartSec(start.toSecondOfDay());
        t.setEndSec(end.toSecondOfDay());
        t.setFeeCents(fee != null ? fee : 0);
        return t;
    }

    public String serialize(NightRuleSnapshot snapshot) {
        try {
            return mapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("修仙规则快照序列化失败", e);
        }
    }

    public NightRuleSnapshot deserialize(String json) {
        try {
            return mapper.readValue(json, NightRuleSnapshot.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("修仙规则快照解析失败", e);
        }
    }

    /** 按本地结束时刻匹配档位（秒级含首含尾，跨午夜用“≥开始 或 ≤结束”） */
    public Integer matchTier(NightRuleSnapshot snapshot, LocalTime endTime) {
        if (snapshot == null || endTime == null || snapshot.getTiers() == null) {
            return null;
        }
        int sec = endTime.toSecondOfDay();
        for (NightRuleSnapshot.Tier t : snapshot.getTiers()) {
            int s = t.getStartSec() != null ? t.getStartSec() : t.getStart().toSecondOfDay();
            int e = t.getEndSec() != null ? t.getEndSec() : t.getEnd().toSecondOfDay();
            boolean hit;
            if (s < e) {
                hit = sec >= s && sec <= e;
            } else {
                hit = sec >= s || sec <= e;
            }
            if (hit) {
                return t.getTier();
            }
        }
        return null;
    }

    public int feeForTier(NightRuleSnapshot snapshot, Integer tier) {
        if (snapshot == null || tier == null || snapshot.getTiers() == null) {
            return 0;
        }
        for (NightRuleSnapshot.Tier t : snapshot.getTiers()) {
            if (tier.equals(t.getTier())) {
                return t.getFeeCents() != null ? t.getFeeCents() : 0;
            }
        }
        return 0;
    }

    /**
     * 整分分摊：按 DM 数值 ID 升序，前 r 人各多 1 分。
     * 返回按 ID 升序的 LinkedHashMap，包含所有参与人（可能为 0 分）。
     */
    public Map<Long, Integer> distribute(int poolCents, Collection<Long> eligibleDmIds) {
        TreeSet<Long> sorted = new TreeSet<>();
        if (eligibleDmIds != null) {
            for (Long id : eligibleDmIds) {
                if (id != null) {
                    sorted.add(id);
                }
            }
        }
        Map<Long, Integer> shares = new LinkedHashMap<>();
        if (sorted.isEmpty()) {
            return shares;
        }
        int pool = Math.max(poolCents, 0);
        int n = sorted.size();
        int base = pool / n;
        int rem = pool % n;
        int idx = 0;
        for (Long dmId : sorted) {
            int share = base + (idx < rem ? 1 : 0);
            shares.put(dmId, share);
            idx++;
        }
        return shares;
    }

    /** 计算某场次的总发放额（全部合资格人份额之和） */
    public int distributedTotal(int poolCents, int recipientCount) {
        if (poolCents <= 0 || recipientCount <= 0) {
            return 0;
        }
        return poolCents;
    }
}

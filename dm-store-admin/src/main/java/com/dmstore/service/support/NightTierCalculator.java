package com.dmstore.service.support;

import com.dmstore.dto.NightTierRow;
import com.dmstore.dto.request.NightConfigRequest;
import com.dmstore.dto.request.NightTierRequest;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.util.MoneyUtil;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 修仙档位纯计算器：档位校验、快照构建、命中档匹配。
 * 不访问数据库，不含时区/当前时间依赖，便于单元测试。
 */
@Component
public class NightTierCalculator {

    private static final int DAY_SECONDS = 86400;

    /** 严格元 -> 分（允许显式 0，拒绝负数 / 超两位小数 / 超 INT 分上限） */
    public int toCentsStrict(BigDecimal yuan) {
        try {
            return MoneyUtil.yuanToCentsStrict(yuan);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), e.getMessage());
        }
    }

    /**
     * 校验并归一化档位：长度 1~3、档号从 1 连续、dayOffset 0/1、起算点严格递增。
     * 返回按 tierNo 升序、基础价已转分的快照档位列表（不强制金额单调递增）。
     */
    public List<NightRuleSnapshot.Tier> validateAndConvert(NightConfigRequest request) {
        if (request == null || request.getTiers() == null || request.getTiers().isEmpty()) {
            throw new BusinessException(ErrorCode.NIGHT_RULE_INVALID.getCode(), "修仙档位不能为空");
        }
        if (request.getTiers().size() > 3) {
            throw new BusinessException(ErrorCode.NIGHT_RULE_INVALID.getCode(), "最多三档");
        }
        List<NightTierRequest> items = new ArrayList<>(request.getTiers());
        for (NightTierRequest item : items) {
            if (item == null) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_REQUIRED.getCode(), "档位不能为空");
            }
            if (item.getTierNo() == null) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_REQUIRED.getCode(), "档号不能为空");
            }
            if (item.getDayOffset() == null) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_REQUIRED.getCode(),
                        "第" + item.getTierNo() + "档缺少起算日偏移");
            }
            if (item.getStartTime() == null) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_REQUIRED.getCode(),
                        "第" + item.getTierNo() + "档缺少起算时间");
            }
            if (item.getAmount() == null) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_REQUIRED.getCode(),
                        "第" + item.getTierNo() + "档缺少金额");
            }
            if (item.getDayOffset() < 0 || item.getDayOffset() > 1) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_ORDER.getCode(),
                        "第" + item.getTierNo() + "档起算日偏移只能是 0 或 1");
            }
            LocalTime start = item.getStartTime();
            if (start.toSecondOfDay() >= DAY_SECONDS) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_ORDER.getCode(),
                        "第" + item.getTierNo() + "档起算时间不能为 24:00 或更晚");
            }
        }
        items.sort(Comparator.comparing(NightTierRequest::getTierNo));
        List<NightRuleSnapshot.Tier> tiers = new ArrayList<>();
        int expectNo = 1;
        long prevSec = -1;
        for (NightTierRequest item : items) {
            if (!Integer.valueOf(expectNo).equals(item.getTierNo())) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_ORDER.getCode(),
                        "档号必须从 1 连续且不重复，缺少第 " + expectNo + " 档");
            }
            long sec = item.getDayOffset().longValue() * DAY_SECONDS + item.getStartTime().toSecondOfDay();
            if (sec <= prevSec) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_ORDER.getCode(),
                        "第 " + item.getTierNo() + " 档起算点必须晚于第 " + (item.getTierNo() - 1) + " 档");
            }
            NightRuleSnapshot.Tier t = new NightRuleSnapshot.Tier();
            t.setTierNo(item.getTierNo());
            t.setDayOffset(item.getDayOffset());
            t.setStartTime(item.getStartTime());
            t.setBaseCents(toCentsStrict(item.getAmount()));
            t.setEffectiveCents(t.getBaseCents());
            tiers.add(t);
            prevSec = sec;
            expectNo++;
        }
        return tiers;
    }

    /** 由取价行构建快照（保存全部 1~3 档，合并特殊日覆盖价） */
    public NightRuleSnapshot buildSnapshot(List<NightTierRow> rows, Long scriptId, Long scriptVersion,
                                           LocalDate openDate) {
        NightRuleSnapshot snap = new NightRuleSnapshot();
        snap.setScriptId(scriptId);
        snap.setScriptVersion(scriptVersion);
        snap.setOpenDate(openDate);
        for (NightTierRow row : rows) {
            NightRuleSnapshot.Tier t = new NightRuleSnapshot.Tier();
            t.setTierNo(row.getTierNo());
            t.setDayOffset(row.getDayOffset());
            t.setStartTime(row.getStartTime());
            t.setBaseCents(row.getBaseCents());
            t.setOverrideCents(row.getOverrideCents());
            t.setEffectiveCents(row.getEffectiveCents() != null ? row.getEffectiveCents() : row.getBaseCents());
            snap.getTiers().add(t);
        }
        return snap;
    }

    /** 命中档：从高到低找第一条“阈值不晚于有效结束”的档；未达到返回 null */
    public Integer matchTier(NightRuleSnapshot snapshot, LocalDateTime effectiveEnd) {
        if (snapshot == null || effectiveEnd == null || snapshot.getTiers() == null) {
            return null;
        }
        List<NightRuleSnapshot.Tier> tiers = new ArrayList<>(snapshot.getTiers());
        tiers.sort(Comparator.comparing(NightRuleSnapshot.Tier::getTierNo).reversed());
        for (NightRuleSnapshot.Tier t : tiers) {
            if (!thresholdAt(snapshot, t).isAfter(effectiveEnd)) {
                return t.getTierNo();
            }
        }
        return null;
    }

    /** 某档的起算完整时间（开场日 + dayOffset 天 + startTime） */
    public LocalDateTime thresholdAt(NightRuleSnapshot snapshot, NightRuleSnapshot.Tier tier) {
        LocalDate base = snapshot.getOpenDate() != null ? snapshot.getOpenDate() : LocalDate.of(1970, 1, 1);
        return base.plusDays(tier.getDayOffset() != null ? tier.getDayOffset() : 0)
                .atTime(tier.getStartTime());
    }

    /** 命中档合并后金额（分）；档不存在返回 0 */
    public int effectiveCents(NightRuleSnapshot snapshot, Integer tierNo) {
        if (snapshot == null || tierNo == null || snapshot.getTiers() == null) {
            return 0;
        }
        for (NightRuleSnapshot.Tier t : snapshot.getTiers()) {
            if (tierNo.equals(t.getTierNo())) {
                return t.getEffectiveCents() != null ? t.getEffectiveCents() : 0;
            }
        }
        return 0;
    }
}

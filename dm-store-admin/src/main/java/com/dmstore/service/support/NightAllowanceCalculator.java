package com.dmstore.service.support;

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
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;

/**
 * 修仙补贴金额与分摊纯计算器（不含档位校验/命中，见 {@link NightTierCalculator}）。
 * 不访问数据库，不含任何时区或当前时间依赖。
 */
@Component
public class NightAllowanceCalculator {

    private final ObjectMapper mapper;

    public NightAllowanceCalculator() {
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    /** 严格元 -> 分（允许显式 0，拒绝负数 / 超两位小数 / 超 INT 分上限） */
    public int toCentsStrict(BigDecimal yuan) {
        try {
            return MoneyUtil.yuanToCentsStrict(yuan);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), e.getMessage());
        }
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
}

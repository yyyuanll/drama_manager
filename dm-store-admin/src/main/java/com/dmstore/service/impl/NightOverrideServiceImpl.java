package com.dmstore.service.impl;

import com.dmstore.dto.request.NightOverrideAmountRequest;
import com.dmstore.dto.request.NightOverrideSaveRequest;
import com.dmstore.dto.response.NightOverrideAmountResponse;
import com.dmstore.dto.response.NightOverrideListResponse;
import com.dmstore.dto.response.NightOverrideResponse;
import com.dmstore.dto.response.NightOverrideSaveResponse;
import com.dmstore.entity.Script;
import com.dmstore.entity.ScriptNightOverride;
import com.dmstore.entity.ScriptNightTier;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.ScriptNightOverrideMapper;
import com.dmstore.mapper.ScriptNightTierMapper;
import com.dmstore.service.NightOverrideService;
import com.dmstore.service.support.NightTierCalculator;
import com.dmstore.service.support.ScriptVersionSupport;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NightOverrideServiceImpl implements NightOverrideService {

    private final ScriptNightOverrideMapper overrideMapper;
    private final ScriptNightTierMapper tierMapper;
    private final SecurityUtil securityUtil;
    private final NightTierCalculator calculator;
    private final ScriptVersionSupport scriptVersionSupport;
    private final Clock clock;

    @Override
    public NightOverrideListResponse list(Long scriptId, String yearMonth) {
        Long storeId = securityUtil.getCurrentStoreId();
        Script script = scriptVersionSupport.getScript(storeId, scriptId);
        YearMonth ym = YearMonth.parse(yearMonth);
        List<ScriptNightOverride> rows = overrideMapper.selectByMonth(storeId, scriptId, ym.atDay(1), ym.atEndOfMonth());
        NightOverrideListResponse resp = new NightOverrideListResponse();
        resp.setRowVersion(script.getRowVersion());
        resp.setOverrides(groupByDate(rows));
        return resp;
    }

    @Override
    @Transactional
    public NightOverrideSaveResponse replace(Long scriptId, LocalDate openDate, NightOverrideSaveRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        Script script = scriptVersionSupport.lockAndVerify(storeId, scriptId, request.getRowVersion());
        LocalDateTime now = LocalDateTime.now(clock);

        List<ScriptNightTier> tiers = tierMapper.selectByScript(storeId, scriptId);
        Set<Integer> enabledTierNos = tiers.stream().map(ScriptNightTier::getTierNo).collect(Collectors.toSet());

        // 校验：只覆盖已启用档位，档号不重复，金额严格转分（0 明确不发）
        List<NightOverrideAmountRequest> amounts = request.getAmounts() != null ? request.getAmounts() : List.of();
        Set<Integer> seen = new HashSet<>();
        Map<Integer, Integer> byTier = new LinkedHashMap<>();
        for (NightOverrideAmountRequest a : amounts) {
            if (a == null || a.getTierNo() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "覆盖档号不能为空");
            }
            if (!enabledTierNos.contains(a.getTierNo())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                        "特殊日不能新增常规规则不存在的第 " + a.getTierNo() + " 档");
            }
            if (!seen.add(a.getTierNo())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "档号重复：" + a.getTierNo());
            }
            byTier.put(a.getTierNo(), calculator.toCentsStrict(a.getAmount()));
        }

        // 整日替换
        overrideMapper.deleteByDate(storeId, scriptId, openDate);
        for (Map.Entry<Integer, Integer> e : byTier.entrySet()) {
            overrideMapper.insert(storeId, scriptId, openDate, e.getKey(), e.getValue());
        }
        int newVersion = scriptVersionSupport.bumpVersion(storeId, scriptId, script.getRowVersion(), now);

        NightOverrideSaveResponse resp = new NightOverrideSaveResponse();
        resp.setRowVersion(newVersion);
        NightOverrideResponse override = new NightOverrideResponse();
        override.setOpenDate(openDate);
        override.setAmounts(byTier.entrySet().stream().map(e -> {
            NightOverrideAmountResponse a = new NightOverrideAmountResponse();
            a.setTierNo(e.getKey());
            a.setAmount(MoneyUtil.centsToYuanStr(e.getValue()));
            return a;
        }).collect(Collectors.toList()));
        resp.setOverride(override);
        return resp;
    }

    private List<NightOverrideResponse> groupByDate(List<ScriptNightOverride> rows) {
        Map<LocalDate, List<ScriptNightOverride>> byDate = new LinkedHashMap<>();
        for (ScriptNightOverride row : rows) {
            byDate.computeIfAbsent(row.getOpenDate(), k -> new ArrayList<>()).add(row);
        }
        List<NightOverrideResponse> result = new ArrayList<>();
        for (Map.Entry<LocalDate, List<ScriptNightOverride>> e : byDate.entrySet()) {
            NightOverrideResponse r = new NightOverrideResponse();
            r.setOpenDate(e.getKey());
            r.setAmounts(e.getValue().stream().map(o -> {
                NightOverrideAmountResponse a = new NightOverrideAmountResponse();
                a.setTierNo(o.getTierNo());
                a.setAmount(MoneyUtil.centsToYuanStr(o.getAmountCents()));
                return a;
            }).collect(Collectors.toList()));
            result.add(r);
        }
        return result;
    }
}

package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dmstore.dto.request.NightShiftOverrideRequest;
import com.dmstore.dto.response.NightShiftOverrideListResponse;
import com.dmstore.dto.response.NightShiftOverrideResponse;
import com.dmstore.entity.NightShiftOverride;
import com.dmstore.entity.Script;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.NightShiftOverrideMapper;
import com.dmstore.service.NightShiftOverrideService;
import com.dmstore.service.support.NightAllowanceCalculator;
import com.dmstore.service.support.ScriptVersionSupport;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NightShiftOverrideServiceImpl implements NightShiftOverrideService {

    private final NightShiftOverrideMapper overrideMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;
    private final NightAllowanceCalculator calculator;
    private final ScriptVersionSupport scriptVersionSupport;
    private final Clock clock;

    @Override
    public NightShiftOverrideListResponse listByScriptAndMonth(Long scriptId, String yearMonth) {
        Long storeId = securityUtil.getCurrentStoreId();
        Script script = scriptVersionSupport.getScript(storeId, scriptId);
        YearMonth ym = YearMonth.parse(yearMonth);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        List<NightShiftOverride> rows = overrideMapper.selectList(new LambdaQueryWrapper<NightShiftOverride>()
                .eq(NightShiftOverride::getStoreId, storeId)
                .eq(NightShiftOverride::getScriptId, scriptId)
                .ge(NightShiftOverride::getOverrideDate, start)
                .le(NightShiftOverride::getOverrideDate, end)
                .orderByAsc(NightShiftOverride::getOverrideDate));
        NightShiftOverrideListResponse resp = new NightShiftOverrideListResponse();
        resp.setRowVersion(script.getRowVersion());
        resp.setOverrides(rows.stream().map(o -> toResponse(o, null)).collect(Collectors.toList()));
        return resp;
    }

    @Override
    @Transactional
    public NightShiftOverrideResponse create(Long scriptId, NightShiftOverrideRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        int a1 = convertNullable(request.getTier1Amount(), "第一档");
        int a2 = convertNullable(request.getTier2Amount(), "第二档");
        int a3 = convertNullable(request.getTier3Amount(), "第三档");

        Script script = scriptVersionSupport.lockAndVerify(storeId, scriptId, request.getRowVersion());
        LocalDateTime now = LocalDateTime.now(clock);
        int newVersion = scriptVersionSupport.bumpVersion(storeId, scriptId, script.getRowVersion(), now);

        NightShiftOverride existing = overrideMapper.selectAnyByDate(storeId, scriptId, request.getOverrideDate());
        if (existing != null) {
            if (existing.getDeleted() != null && existing.getDeleted() == 0) {
                throw new BusinessException(ErrorCode.CONFLICT.getCode(), "该剧本此日期已有特殊日配置，请编辑");
            }
            overrideMapper.restoreRow(existing.getOverrideId(), request.getOverrideType(),
                    nullableCents(a1), nullableCents(a2), nullableCents(a3), request.getDescription());
            NightShiftOverride restored = overrideMapper.selectAnyById(storeId, scriptId, existing.getOverrideId());
            return toResponse(restored, newVersion);
        }
        NightShiftOverride row = new NightShiftOverride();
        row.setOverrideId(snowflakeIdUtil.nextId());
        row.setStoreId(storeId);
        row.setScriptId(scriptId);
        row.setOverrideDate(request.getOverrideDate());
        row.setOverrideType(request.getOverrideType());
        row.setTier1Amount(nullableCents(a1));
        row.setTier2Amount(nullableCents(a2));
        row.setTier3Amount(nullableCents(a3));
        row.setDescription(request.getDescription());
        row.setCreatedBy(securityUtil.getCurrentUserId());
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        overrideMapper.insert(row);
        return toResponse(row, newVersion);
    }

    @Override
    @Transactional
    public NightShiftOverrideResponse update(Long scriptId, Long overrideId, NightShiftOverrideRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        int a1 = convertNullable(request.getTier1Amount(), "第一档");
        int a2 = convertNullable(request.getTier2Amount(), "第二档");
        int a3 = convertNullable(request.getTier3Amount(), "第三档");

        Script script = scriptVersionSupport.lockAndVerify(storeId, scriptId, request.getRowVersion());
        LocalDateTime now = LocalDateTime.now(clock);
        int newVersion = scriptVersionSupport.bumpVersion(storeId, scriptId, script.getRowVersion(), now);

        NightShiftOverride current = overrideMapper.selectAnyById(storeId, scriptId, overrideId);
        if (current == null || (current.getDeleted() != null && current.getDeleted() != 0)) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "特殊日覆盖不存在");
        }
        NightShiftOverride target = overrideMapper.selectAnyByDate(storeId, scriptId, request.getOverrideDate());
        if (target != null && !Objects.equals(target.getOverrideId(), overrideId)) {
            if (target.getDeleted() != null && target.getDeleted() == 0) {
                throw new BusinessException(ErrorCode.CONFLICT.getCode(), "目标日期已有特殊日配置");
            }
            // 目标日期为软删行：恢复目标行并软删当前行，避免唯一键冲突
            overrideMapper.restoreRow(target.getOverrideId(), request.getOverrideType(),
                    nullableCents(a1), nullableCents(a2), nullableCents(a3), request.getDescription());
            overrideMapper.softDeleteExplicit(current.getOverrideId());
            NightShiftOverride restored = overrideMapper.selectAnyById(storeId, scriptId, target.getOverrideId());
            return toResponse(restored, newVersion);
        }
        current.setOverrideDate(request.getOverrideDate());
        current.setOverrideType(request.getOverrideType());
        current.setTier1Amount(nullableCents(a1));
        current.setTier2Amount(nullableCents(a2));
        current.setTier3Amount(nullableCents(a3));
        current.setDescription(request.getDescription());
        current.setUpdatedAt(now);
        overrideMapper.updateExplicit(overrideId, current.getOverrideDate(), current.getOverrideType(),
                current.getTier1Amount(), current.getTier2Amount(), current.getTier3Amount(),
                current.getDescription());
        return toResponse(current, newVersion);
    }

    @Override
    @Transactional
    public Integer delete(Long scriptId, Long overrideId, Integer rowVersion) {
        Long storeId = securityUtil.getCurrentStoreId();
        Script script = scriptVersionSupport.lockAndVerify(storeId, scriptId, rowVersion);
        LocalDateTime now = LocalDateTime.now(clock);
        int newVersion = scriptVersionSupport.bumpVersion(storeId, scriptId, script.getRowVersion(), now);
        NightShiftOverride current = overrideMapper.selectAnyById(storeId, scriptId, overrideId);
        if (current == null || (current.getDeleted() != null && current.getDeleted() != 0)) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "特殊日覆盖不存在");
        }
        overrideMapper.softDeleteExplicit(overrideId);
        return newVersion;
    }

    private int convertNullable(BigDecimal yuan, String label) {
        if (yuan == null) {
            return -1;
        }
        return calculator.toCentsStrict(yuan);
    }

    private Integer nullableCents(int value) {
        return value < 0 ? null : value;
    }

    private NightShiftOverrideResponse toResponse(NightShiftOverride o, Integer rowVersion) {
        NightShiftOverrideResponse r = new NightShiftOverrideResponse();
        r.setOverrideId(o.getOverrideId());
        r.setScriptId(o.getScriptId());
        r.setStoreId(o.getStoreId());
        r.setOverrideDate(o.getOverrideDate());
        r.setOverrideType(o.getOverrideType());
        r.setTier1Amount(o.getTier1Amount() != null ? MoneyUtil.centsToYuanStr(o.getTier1Amount()) : null);
        r.setTier2Amount(o.getTier2Amount() != null ? MoneyUtil.centsToYuanStr(o.getTier2Amount()) : null);
        r.setTier3Amount(o.getTier3Amount() != null ? MoneyUtil.centsToYuanStr(o.getTier3Amount()) : null);
        r.setDescription(o.getDescription());
        r.setRowVersion(rowVersion);
        r.setCreatedAt(o.getCreatedAt());
        r.setUpdatedAt(o.getUpdatedAt());
        return r;
    }
}

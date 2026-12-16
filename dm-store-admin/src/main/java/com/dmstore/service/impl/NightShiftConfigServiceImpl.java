package com.dmstore.service.impl;

import com.dmstore.dto.request.NightShiftConfigSaveRequest;
import com.dmstore.dto.response.NightConfigResponse;
import com.dmstore.dto.response.NightTierResponse;
import com.dmstore.entity.Script;
import com.dmstore.entity.ScriptNightTier;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.ScriptNightTierMapper;
import com.dmstore.service.NightShiftConfigService;
import com.dmstore.service.support.NightRuleSnapshot;
import com.dmstore.service.support.NightTierCalculator;
import com.dmstore.service.support.NightTierWriteSupport;
import com.dmstore.service.support.ScriptVersionSupport;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NightShiftConfigServiceImpl implements NightShiftConfigService {

    private final ScriptNightTierMapper scriptNightTierMapper;
    private final SecurityUtil securityUtil;
    private final NightTierCalculator calculator;
    private final NightTierWriteSupport nightTierWriteSupport;
    private final ScriptVersionSupport scriptVersionSupport;
    private final Clock clock;

    @Override
    public NightConfigResponse getByScript(Long scriptId) {
        Long storeId = securityUtil.getCurrentStoreId();
        Script script = scriptVersionSupport.getScript(storeId, scriptId);
        List<ScriptNightTier> tiers = scriptNightTierMapper.selectByScript(storeId, scriptId);
        if (tiers.isEmpty()) {
            throw new BusinessException(ErrorCode.NIGHT_SHIFT_CONFIG_NOT_FOUND);
        }
        return toResponse(scriptId, tiers, script.getRowVersion());
    }

    @Override
    @Transactional
    public NightConfigResponse save(Long scriptId, NightShiftConfigSaveRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        List<NightRuleSnapshot.Tier> tiers = calculator.validateAndConvert(request.getNightConfig());

        Script script = scriptVersionSupport.lockAndVerify(storeId, scriptId, request.getRowVersion());
        LocalDateTime now = LocalDateTime.now(clock);
        int newVersion = scriptVersionSupport.bumpVersion(storeId, scriptId, script.getRowVersion(), now);

        nightTierWriteSupport.replaceTiers(storeId, scriptId, tiers);
        return toResponse(scriptId, scriptNightTierMapper.selectByScript(storeId, scriptId), newVersion);
    }

    private NightConfigResponse toResponse(Long scriptId, List<ScriptNightTier> tiers, Integer rowVersion) {
        NightConfigResponse r = new NightConfigResponse();
        r.setScriptId(scriptId);
        r.setTiers(tiers.stream().map(this::toTierResponse).collect(Collectors.toList()));
        r.setRowVersion(rowVersion);
        if (!tiers.isEmpty()) {
            r.setCreatedAt(tiers.get(0).getCreatedAt());
            r.setUpdatedAt(tiers.get(tiers.size() - 1).getUpdatedAt());
        }
        return r;
    }

    private NightTierResponse toTierResponse(ScriptNightTier t) {
        NightTierResponse r = new NightTierResponse();
        r.setTierNo(t.getTierNo());
        r.setDayOffset(t.getDayOffset());
        r.setStartTime(t.getStartTime());
        r.setAmount(MoneyUtil.centsToYuanStr(t.getAmountCents() != null ? t.getAmountCents() : 0));
        return r;
    }
}

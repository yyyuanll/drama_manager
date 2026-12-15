package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.dmstore.dto.request.NightShiftConfigRequest;
import com.dmstore.dto.request.NightShiftConfigSaveRequest;
import com.dmstore.dto.response.NightShiftConfigResponse;
import com.dmstore.entity.NightShiftConfig;
import com.dmstore.entity.Script;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.NightShiftConfigMapper;
import com.dmstore.service.NightShiftConfigService;
import com.dmstore.service.support.NightAllowanceCalculator;
import com.dmstore.service.support.ScriptVersionSupport;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class NightShiftConfigServiceImpl implements NightShiftConfigService {

    private final NightShiftConfigMapper nightShiftConfigMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;
    private final NightAllowanceCalculator calculator;
    private final ScriptVersionSupport scriptVersionSupport;
    private final Clock clock;

    @Override
    public NightShiftConfigResponse getByScript(Long scriptId) {
        Long storeId = securityUtil.getCurrentStoreId();
        Script script = scriptVersionSupport.getScript(storeId, scriptId);
        NightShiftConfig config = findConfig(storeId, scriptId);
        if (config == null) {
            throw new BusinessException(ErrorCode.NIGHT_SHIFT_CONFIG_NOT_FOUND);
        }
        return toResponse(config, script.getRowVersion());
    }

    @Override
    @Transactional
    public NightShiftConfigResponse save(Long scriptId, NightShiftConfigSaveRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        NightShiftConfigRequest nc = request.getNightConfig();
        int[] fees = calculator.validateConfigAndConvert(nc);

        Script script = scriptVersionSupport.lockAndVerify(storeId, scriptId, request.getRowVersion());
        LocalDateTime now = LocalDateTime.now(clock);
        int newVersion = scriptVersionSupport.bumpVersion(storeId, scriptId, script.getRowVersion(), now);

        NightShiftConfig config = findConfig(storeId, scriptId);
        if (config != null) {
            apply(config, nc, fees);
            config.setUpdatedAt(now);
            nightShiftConfigMapper.update(null, new LambdaUpdateWrapper<NightShiftConfig>()
                    .eq(NightShiftConfig::getConfigId, config.getConfigId())
                    .set(NightShiftConfig::getTier1Start, config.getTier1Start())
                    .set(NightShiftConfig::getTier1End, config.getTier1End())
                    .set(NightShiftConfig::getTier1Amount, config.getTier1Amount())
                    .set(NightShiftConfig::getTier2Start, config.getTier2Start())
                    .set(NightShiftConfig::getTier2End, config.getTier2End())
                    .set(NightShiftConfig::getTier2Amount, config.getTier2Amount())
                    .set(NightShiftConfig::getTier3Start, config.getTier3Start())
                    .set(NightShiftConfig::getTier3End, config.getTier3End())
                    .set(NightShiftConfig::getTier3Amount, config.getTier3Amount())
                    .set(NightShiftConfig::getRemark, config.getRemark())
                    .set(NightShiftConfig::getUpdatedAt, now));
        } else {
            config = new NightShiftConfig();
            config.setConfigId(snowflakeIdUtil.nextId());
            config.setStoreId(storeId);
            config.setScriptId(scriptId);
            apply(config, nc, fees);
            config.setCreatedAt(now);
            config.setUpdatedAt(now);
            nightShiftConfigMapper.insert(config);
        }
        return toResponse(config, newVersion);
    }

    private NightShiftConfig findConfig(Long storeId, Long scriptId) {
        return nightShiftConfigMapper.selectOne(new LambdaQueryWrapper<NightShiftConfig>()
                .eq(NightShiftConfig::getStoreId, storeId)
                .eq(NightShiftConfig::getScriptId, scriptId));
    }

    private void apply(NightShiftConfig config, NightShiftConfigRequest nc, int[] fees) {
        config.setTier1Start(nc.getTier1Start());
        config.setTier1End(nc.getTier1End());
        config.setTier1Amount(fees[0]);
        config.setTier2Start(nc.getTier2Start());
        config.setTier2End(nc.getTier2End());
        config.setTier2Amount(fees[1]);
        config.setTier3Start(nc.getTier3Start());
        config.setTier3End(nc.getTier3End());
        config.setTier3Amount(fees[2]);
        config.setRemark(nc.getRemark());
    }

    private NightShiftConfigResponse toResponse(NightShiftConfig c, Integer rowVersion) {
        NightShiftConfigResponse r = new NightShiftConfigResponse();
        r.setConfigId(c.getConfigId());
        r.setStoreId(c.getStoreId());
        r.setScriptId(c.getScriptId());
        r.setTier1Start(c.getTier1Start());
        r.setTier1End(c.getTier1End());
        r.setTier1Amount(MoneyUtil.centsToYuanStr(c.getTier1Amount() != null ? c.getTier1Amount() : 0));
        r.setTier2Start(c.getTier2Start());
        r.setTier2End(c.getTier2End());
        r.setTier2Amount(MoneyUtil.centsToYuanStr(c.getTier2Amount() != null ? c.getTier2Amount() : 0));
        r.setTier3Start(c.getTier3Start());
        r.setTier3End(c.getTier3End());
        r.setTier3Amount(MoneyUtil.centsToYuanStr(c.getTier3Amount() != null ? c.getTier3Amount() : 0));
        r.setRemark(c.getRemark());
        r.setRowVersion(rowVersion);
        r.setCreatedAt(c.getCreatedAt());
        r.setUpdatedAt(c.getUpdatedAt());
        return r;
    }
}

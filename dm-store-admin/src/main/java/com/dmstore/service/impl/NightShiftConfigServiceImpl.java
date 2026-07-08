package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dmstore.dto.request.NightShiftConfigRequest;
import com.dmstore.dto.response.NightShiftConfigResponse;
import com.dmstore.entity.NightShiftConfig;
import com.dmstore.entity.SysUser;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.NightShiftConfigMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.NightShiftConfigService;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class NightShiftConfigServiceImpl implements NightShiftConfigService {

    private final NightShiftConfigMapper nightShiftConfigMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;

    @Override
    public NightShiftConfigResponse getByStoreId() {
        Long storeId = getCurrentStoreId();
        NightShiftConfig config = nightShiftConfigMapper.selectOne(
                new LambdaQueryWrapper<NightShiftConfig>()
                        .eq(NightShiftConfig::getStoreId, storeId));
        if (config == null) {
            throw new BusinessException(ErrorCode.NIGHT_SHIFT_CONFIG_NOT_FOUND);
        }
        return toResponse(config);
    }

    @Override
    public NightShiftConfigResponse saveOrUpdate(NightShiftConfigRequest request) {
        Long storeId = getCurrentStoreId();
        NightShiftConfig existing = nightShiftConfigMapper.selectOne(
                new LambdaQueryWrapper<NightShiftConfig>()
                        .eq(NightShiftConfig::getStoreId, storeId));

        NightShiftConfig config;
        if (existing != null) {
            config = existing;
        } else {
            config = new NightShiftConfig();
            config.setStoreId(storeId);
            config.setCreatedAt(LocalDateTime.now());
        }

        config.setTier1Start(request.getTier1Start());
        config.setTier1End(request.getTier1End());
        config.setTier1Amount(MoneyUtil.yuanToCents(request.getTier1Amount()));
        config.setTier2Start(request.getTier2Start());
        config.setTier2End(request.getTier2End());
        config.setTier2Amount(MoneyUtil.yuanToCents(request.getTier2Amount()));
        config.setTier3Start(request.getTier3Start());
        config.setTier3End(request.getTier3End());
        config.setTier3Amount(MoneyUtil.yuanToCents(request.getTier3Amount()));
        config.setRemark(request.getRemark());
        config.setUpdatedAt(LocalDateTime.now());

        if (existing != null) {
            nightShiftConfigMapper.updateById(config);
        } else {
            nightShiftConfigMapper.insert(config);
        }

        return toResponse(config);
    }

    private Long getCurrentStoreId() {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || user.getStoreId() == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return user.getStoreId();
    }

    private NightShiftConfigResponse toResponse(NightShiftConfig config) {
        NightShiftConfigResponse response = new NightShiftConfigResponse();
        response.setConfigId(config.getConfigId());
        response.setStoreId(config.getStoreId());
        response.setTier1Start(config.getTier1Start());
        response.setTier1End(config.getTier1End());
        response.setTier1Amount(MoneyUtil.centsToYuanStr(config.getTier1Amount()));
        response.setTier2Start(config.getTier2Start());
        response.setTier2End(config.getTier2End());
        response.setTier2Amount(MoneyUtil.centsToYuanStr(config.getTier2Amount()));
        response.setTier3Start(config.getTier3Start());
        response.setTier3End(config.getTier3End());
        response.setTier3Amount(MoneyUtil.centsToYuanStr(config.getTier3Amount()));
        response.setRemark(config.getRemark());
        response.setCreatedAt(config.getCreatedAt());
        response.setUpdatedAt(config.getUpdatedAt());
        return response;
    }
}

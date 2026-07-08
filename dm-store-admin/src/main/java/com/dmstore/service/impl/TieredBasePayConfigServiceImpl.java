package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dmstore.dto.request.TieredBasePayConfigRequest;
import com.dmstore.dto.response.TieredBasePayConfigResponse;
import com.dmstore.entity.SysUser;
import com.dmstore.entity.TieredBasePayConfig;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.mapper.TieredBasePayConfigMapper;
import com.dmstore.service.TieredBasePayConfigService;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TieredBasePayConfigServiceImpl implements TieredBasePayConfigService {

    private final TieredBasePayConfigMapper tieredBasePayConfigMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;

    @Override
    public List<TieredBasePayConfigResponse> list() {
        Long storeId = getCurrentStoreId();
        return listByStore(storeId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<TieredBasePayConfigResponse> saveAll(TieredBasePayConfigRequest request) {
        Long storeId = getCurrentStoreId();

        // 按 minSessions 升序排序后保存
        List<TieredBasePayConfigRequest.TierItem> sorted = request.getTiers().stream()
                .sorted(Comparator.comparingInt(TieredBasePayConfigRequest.TierItem::getMinSessions))
                .collect(Collectors.toList());

        // 软删除旧档位
        LambdaQueryWrapper<TieredBasePayConfig> delWrapper = new LambdaQueryWrapper<TieredBasePayConfig>()
                .eq(TieredBasePayConfig::getStoreId, storeId);
        tieredBasePayConfigMapper.delete(delWrapper);

        // 插入新档位
        List<TieredBasePayConfig> saved = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            TieredBasePayConfigRequest.TierItem item = sorted.get(i);
            TieredBasePayConfig config = new TieredBasePayConfig();
            config.setStoreId(storeId);
            config.setMinSessions(item.getMinSessions());
            config.setBasePayCents(MoneyUtil.yuanToCents(item.getBasePay()));
            config.setSortOrder(i);
            config.setRemark(item.getRemark());
            config.setCreatedAt(LocalDateTime.now());
            config.setUpdatedAt(LocalDateTime.now());
            tieredBasePayConfigMapper.insert(config);
            saved.add(config);
        }
        return saved.stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    public int resolveBasePay(Long storeId, int sessionCount) {
        if (storeId == null) {
            return 0;
        }
        // 在 minSessions <= sessionCount 的档位中，取 minSessions 最大的那一档
        return listByStore(storeId).stream()
                .filter(t -> t.getMinSessions() != null && t.getMinSessions() <= sessionCount)
                .max(Comparator.comparingInt(TieredBasePayConfig::getMinSessions))
                .map(t -> t.getBasePayCents() != null ? t.getBasePayCents() : 0)
                .orElse(0);
    }

    private List<TieredBasePayConfig> listByStore(Long storeId) {
        return tieredBasePayConfigMapper.selectList(new LambdaQueryWrapper<TieredBasePayConfig>()
                .eq(TieredBasePayConfig::getStoreId, storeId)
                .orderByAsc(TieredBasePayConfig::getMinSessions));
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

    private TieredBasePayConfigResponse toResponse(TieredBasePayConfig config) {
        TieredBasePayConfigResponse r = new TieredBasePayConfigResponse();
        r.setConfigId(config.getConfigId());
        r.setStoreId(config.getStoreId());
        r.setMinSessions(config.getMinSessions());
        r.setBasePay(MoneyUtil.centsToYuanStr(config.getBasePayCents()));
        r.setSortOrder(config.getSortOrder());
        r.setRemark(config.getRemark());
        r.setCreatedAt(config.getCreatedAt());
        r.setUpdatedAt(config.getUpdatedAt());
        return r;
    }
}

package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dmstore.dto.request.NightShiftOverrideRequest;
import com.dmstore.entity.NightShiftOverride;
import com.dmstore.entity.SysUser;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.NightShiftOverrideMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.NightShiftOverrideService;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NightShiftOverrideServiceImpl implements NightShiftOverrideService {

    private final NightShiftOverrideMapper nightShiftOverrideMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;

    @Override
    public List<NightShiftOverride> listByStoreIdAndMonth(String yearMonth) {
        Long storeId = getCurrentStoreId();
        YearMonth ym = YearMonth.parse(yearMonth);
        LocalDate startDate = ym.atDay(1);
        LocalDate endDate = ym.atEndOfMonth();

        LambdaQueryWrapper<NightShiftOverride> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NightShiftOverride::getStoreId, storeId)
                .ge(NightShiftOverride::getOverrideDate, startDate)
                .le(NightShiftOverride::getOverrideDate, endDate)
                .orderByAsc(NightShiftOverride::getOverrideDate);

        return nightShiftOverrideMapper.selectList(wrapper);
    }

    @Override
    public NightShiftOverride create(NightShiftOverrideRequest request) {
        Long storeId = getCurrentStoreId();
        Long userId = securityUtil.getCurrentUserId();

        NightShiftOverride override = new NightShiftOverride();
        override.setStoreId(storeId);
        override.setOverrideDate(request.getOverrideDate());
        override.setOverrideType(request.getOverrideType());
        override.setTier1Amount(request.getTier1Amount() != null ? MoneyUtil.yuanToCents(request.getTier1Amount()) : null);
        override.setTier2Amount(request.getTier2Amount() != null ? MoneyUtil.yuanToCents(request.getTier2Amount()) : null);
        override.setTier3Amount(request.getTier3Amount() != null ? MoneyUtil.yuanToCents(request.getTier3Amount()) : null);
        override.setDescription(request.getDescription());
        override.setCreatedBy(userId);
        override.setCreatedAt(LocalDateTime.now());
        override.setUpdatedAt(LocalDateTime.now());

        nightShiftOverrideMapper.insert(override);
        return override;
    }

    @Override
    public NightShiftOverride update(Long overrideId, NightShiftOverrideRequest request) {
        Long storeId = getCurrentStoreId();
        NightShiftOverride override = nightShiftOverrideMapper.selectById(overrideId);
        if (override == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        if (!override.getStoreId().equals(storeId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        override.setOverrideDate(request.getOverrideDate());
        override.setOverrideType(request.getOverrideType());
        override.setTier1Amount(request.getTier1Amount() != null ? MoneyUtil.yuanToCents(request.getTier1Amount()) : null);
        override.setTier2Amount(request.getTier2Amount() != null ? MoneyUtil.yuanToCents(request.getTier2Amount()) : null);
        override.setTier3Amount(request.getTier3Amount() != null ? MoneyUtil.yuanToCents(request.getTier3Amount()) : null);
        override.setDescription(request.getDescription());
        override.setUpdatedAt(LocalDateTime.now());

        nightShiftOverrideMapper.updateById(override);
        return override;
    }

    @Override
    public void delete(Long overrideId) {
        Long storeId = getCurrentStoreId();
        NightShiftOverride override = nightShiftOverrideMapper.selectById(overrideId);
        if (override == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        if (!override.getStoreId().equals(storeId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        nightShiftOverrideMapper.deleteById(overrideId);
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
}

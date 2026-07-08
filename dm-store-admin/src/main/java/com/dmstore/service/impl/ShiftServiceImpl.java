package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.ShiftCreateRequest;
import com.dmstore.dto.response.ShiftResponse;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.Shift;
import com.dmstore.entity.SysUser;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.ShiftMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.ShiftService;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShiftServiceImpl implements ShiftService {

    /** 待打卡 */
    private static final int STATUS_PENDING = 1;
    /** 已签到 */
    private static final int STATUS_CHECKED_IN = 2;
    /** 已签退 */
    private static final int STATUS_CHECKED_OUT = 3;

    private final ShiftMapper shiftMapper;
    private final DmStaffMapper dmStaffMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    @Transactional
    public ShiftResponse create(ShiftCreateRequest request) {
        // 校验DM存在
        DmStaff staff = dmStaffMapper.selectById(request.getDmId());
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }

        Shift shift = new Shift();
        shift.setShiftId(snowflakeIdUtil.nextId());
        shift.setDmId(request.getDmId());
        shift.setStoreId(getCurrentStoreId());
        shift.setShiftDate(request.getShiftDate());
        shift.setShiftType(request.getShiftType());
        shift.setStartTime(request.getStartTime());
        shift.setEndTime(request.getEndTime());
        shift.setStatus(STATUS_PENDING);
        shift.setBasePay(calculateDefaultBasePay(staff, request));
        shift.setCreatedAt(LocalDateTime.now());
        shift.setUpdatedAt(LocalDateTime.now());
        shiftMapper.insert(shift);
        return toResponse(shift);
    }

    @Override
    @Transactional
    public ShiftResponse update(Long shiftId, ShiftCreateRequest request) {
        Shift shift = shiftMapper.selectById(shiftId);
        if (shift == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "值班记录不存在");
        }
        // 仅待打卡状态可修改
        if (shift.getStatus() != STATUS_PENDING) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "仅待打卡状态可修改");
        }

        DmStaff staff = dmStaffMapper.selectById(request.getDmId());
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }

        shift.setDmId(request.getDmId());
        shift.setShiftDate(request.getShiftDate());
        shift.setShiftType(request.getShiftType());
        shift.setStartTime(request.getStartTime());
        shift.setEndTime(request.getEndTime());
        shift.setBasePay(calculateDefaultBasePay(staff, request));
        shift.setUpdatedAt(LocalDateTime.now());
        shiftMapper.updateById(shift);
        return toResponse(shift);
    }

    @Override
    public ShiftResponse getById(Long shiftId) {
        Shift shift = shiftMapper.selectById(shiftId);
        if (shift == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "值班记录不存在");
        }
        return toResponse(shift);
    }

    @Override
    public Page<ShiftResponse> list(Integer page, Integer size, Long dmId,
                                     LocalDate startDate, LocalDate endDate) {
        LambdaQueryWrapper<Shift> wrapper = new LambdaQueryWrapper<>();
        if (dmId != null) {
            wrapper.eq(Shift::getDmId, dmId);
        }
        if (startDate != null) {
            wrapper.ge(Shift::getShiftDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(Shift::getShiftDate, endDate);
        }
        wrapper.orderByDesc(Shift::getShiftDate).orderByAsc(Shift::getStartTime);

        Page<Shift> pg = new Page<>(page, size);
        Page<Shift> result = shiftMapper.selectPage(pg, wrapper);

        List<ShiftResponse> records = result.getRecords().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());

        Page<ShiftResponse> responsePage = new Page<>(page, size, result.getTotal());
        responsePage.setRecords(records);
        return responsePage;
    }

    @Override
    @Transactional
    public void checkIn(Long shiftId) {
        Shift shift = shiftMapper.selectById(shiftId);
        if (shift == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "值班记录不存在");
        }
        if (shift.getStatus() != STATUS_PENDING) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "仅待打卡状态可签到");
        }

        shift.setActualStart(LocalTime.now());
        shift.setStatus(STATUS_CHECKED_IN);
        shift.setUpdatedAt(LocalDateTime.now());
        shiftMapper.updateById(shift);
    }

    @Override
    @Transactional
    public void checkOut(Long shiftId) {
        Shift shift = shiftMapper.selectById(shiftId);
        if (shift == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "值班记录不存在");
        }
        if (shift.getStatus() != STATUS_CHECKED_IN) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "仅已签到状态可签退");
        }

        LocalTime now = LocalTime.now();
        shift.setActualEnd(now);
        shift.setStatus(STATUS_CHECKED_OUT);

        // 根据实际打卡时长计算薪资
        if (shift.getActualStart() != null) {
            DmStaff staff = dmStaffMapper.selectById(shift.getDmId());
            if (staff != null && staff.getHourlyBasePay() != null && staff.getHourlyBasePay() > 0) {
                long minutes = Duration.between(shift.getActualStart(), now).toMinutes();
                if (minutes > 0) {
                    int hourlyPay = staff.getHourlyBasePay();
                    int pay = (int) (hourlyPay * (minutes / 60.0));
                    shift.setBasePay(pay);
                }
            }
        }

        shift.setUpdatedAt(LocalDateTime.now());
        shiftMapper.updateById(shift);
    }

    /**
     * 根据DM的时薪和排班时长计算默认底薪（单位：分）
     */
    private int calculateDefaultBasePay(DmStaff staff, ShiftCreateRequest request) {
        // 日薪制：按日薪计算
        if (staff.getDailyBasePay() != null && staff.getDailyBasePay() > 0) {
            return staff.getDailyBasePay();
        }
        // 时薪制：按时薪 * 小时数计算
        if (staff.getHourlyBasePay() != null && staff.getHourlyBasePay() > 0) {
            long minutes = Duration.between(request.getStartTime(), request.getEndTime()).toMinutes();
            if (minutes < 0) {
                minutes += 24 * 60;
            }
            return (int) (staff.getHourlyBasePay() * (minutes / 60.0));
        }
        return 0;
    }

    private ShiftResponse toResponse(Shift shift) {
        ShiftResponse rsp = new ShiftResponse();
        rsp.setShiftId(shift.getShiftId());
        rsp.setDmId(shift.getDmId());
        rsp.setStoreId(shift.getStoreId());
        rsp.setShiftDate(shift.getShiftDate());
        rsp.setShiftType(shift.getShiftType());
        rsp.setStartTime(shift.getStartTime());
        rsp.setEndTime(shift.getEndTime());
        rsp.setActualStart(shift.getActualStart());
        rsp.setActualEnd(shift.getActualEnd());
        rsp.setStatus(shift.getStatus());
        rsp.setBasePay(ShiftResponse.formatMoney(shift.getBasePay()));
        rsp.setRemark(shift.getRemark());
        rsp.setCreatedAt(shift.getCreatedAt());
        rsp.setUpdatedAt(shift.getUpdatedAt());

        // 填充DM姓名
        if (shift.getDmId() != null) {
            DmStaff staff = dmStaffMapper.selectById(shift.getDmId());
            rsp.setDmName(staff != null ? staff.getName() : null);
        }

        return rsp;
    }

    private Long getCurrentStoreId() {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            return null;
        }
        SysUser user = sysUserMapper.selectById(userId);
        return user != null ? user.getStoreId() : null;
    }
}

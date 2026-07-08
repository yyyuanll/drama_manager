package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.LeaveCreateRequest;
import com.dmstore.dto.response.LeaveResponse;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.LeaveRecord;
import com.dmstore.entity.SysUser;
import com.dmstore.enums.LeaveStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.LeaveRecordMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.LeaveRecordService;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LeaveRecordServiceImpl implements LeaveRecordService {

    private final LeaveRecordMapper leaveRecordMapper;
    private final DmStaffMapper dmStaffMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    @Transactional
    public LeaveRecord create(LeaveCreateRequest request) {
        // 校验DM存在
        DmStaff staff = dmStaffMapper.selectById(request.getDmId());
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }

        LeaveRecord record = new LeaveRecord();
        record.setLeaveId(snowflakeIdUtil.nextId());
        record.setDmId(request.getDmId());
        record.setStoreId(getCurrentStoreId());
        record.setLeaveType(request.getLeaveType());
        record.setStartDate(request.getStartDate());
        record.setEndDate(request.getEndDate());
        record.setStartTime(request.getStartTime());
        record.setEndTime(request.getEndTime());
        record.setReason(request.getReason());
        record.setStatus(LeaveStatusEnum.ACTIVE.getCode());
        record.setCreatedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        leaveRecordMapper.insert(record);
        return record;
    }

    @Override
    @Transactional
    public LeaveRecord update(Long leaveId, LeaveCreateRequest request) {
        LeaveRecord record = leaveRecordMapper.selectById(leaveId);
        if (record == null) {
            throw new BusinessException(ErrorCode.LEAVE_NOT_FOUND);
        }
        // 已取消的记录不允许修改
        if (Objects.equals(record.getStatus(), LeaveStatusEnum.CANCELLED.getCode())) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "已取消的请假记录不可修改");
        }

        record.setDmId(request.getDmId());
        record.setLeaveType(request.getLeaveType());
        record.setStartDate(request.getStartDate());
        record.setEndDate(request.getEndDate());
        record.setStartTime(request.getStartTime());
        record.setEndTime(request.getEndTime());
        record.setReason(request.getReason());
        record.setUpdatedAt(LocalDateTime.now());
        leaveRecordMapper.updateById(record);
        return record;
    }

    @Override
    @Transactional
    public void delete(Long leaveId) {
        LeaveRecord record = leaveRecordMapper.selectById(leaveId);
        if (record == null) {
            throw new BusinessException(ErrorCode.LEAVE_NOT_FOUND);
        }
        leaveRecordMapper.deleteById(leaveId);
    }

    @Override
    public Page<LeaveResponse> list(Integer page, Integer size, Long dmId, Integer status,
                                     LocalDate startDate, LocalDate endDate) {
        LambdaQueryWrapper<LeaveRecord> wrapper = new LambdaQueryWrapper<>();
        if (dmId != null) {
            wrapper.eq(LeaveRecord::getDmId, dmId);
        }
        if (status != null) {
            wrapper.eq(LeaveRecord::getStatus, status);
        }
        if (startDate != null) {
            wrapper.ge(LeaveRecord::getEndDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(LeaveRecord::getStartDate, endDate);
        }
        wrapper.orderByDesc(LeaveRecord::getCreatedAt);

        Page<LeaveRecord> pg = new Page<>(page, size);
        Page<LeaveRecord> result = leaveRecordMapper.selectPage(pg, wrapper);

        List<LeaveResponse> records = result.getRecords().stream()
                .map(r -> {
                    LeaveResponse rsp = LeaveResponse.from(r);
                    // 填充DM姓名
                    DmStaff staff = dmStaffMapper.selectById(r.getDmId());
                    if (staff != null) {
                        rsp.setDmName(staff.getName());
                    }
                    return rsp;
                })
                .collect(Collectors.toList());

        Page<LeaveResponse> responsePage = new Page<>(page, size, result.getTotal());
        responsePage.setRecords(records);
        return responsePage;
    }

    @Override
    public LeaveRecord getById(Long leaveId) {
        LeaveRecord record = leaveRecordMapper.selectById(leaveId);
        if (record == null) {
            throw new BusinessException(ErrorCode.LEAVE_NOT_FOUND);
        }
        return record;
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

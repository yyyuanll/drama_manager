package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.SeatActivityCreateRequest;
import com.dmstore.dto.request.SeatGrantRequest;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.SeatActivityResponse;
import com.dmstore.dto.response.SeatGrantRecordResponse;
import com.dmstore.entity.*;
import com.dmstore.enums.ActivityStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.*;
import com.dmstore.service.SeatActivityService;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SeatActivityServiceImpl implements SeatActivityService {

    private final SeatActivityMapper seatActivityMapper;
    private final SeatActivityRuleMapper seatActivityRuleMapper;
    private final SeatGrantRecordMapper seatGrantRecordMapper;
    private final SeatLockRecordMapper seatLockRecordMapper;
    private final MemberMapper memberMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    @Transactional
    public SeatActivityResponse create(SeatActivityCreateRequest request) {
        SeatActivity activity = new SeatActivity();
        activity.setActivityId(snowflakeIdUtil.nextId());
        activity.setName(request.getName());
        activity.setActivityType(request.getActivityType());
        activity.setStartDate(request.getStartDate());
        activity.setEndDate(request.getEndDate());
        activity.setDescription(request.getDescription());
        activity.setStatus(ActivityStatusEnum.DRAFT.getCode());
        activity.setCreatedBy(securityUtil.getCurrentUserId());
        activity.setCreatedAt(LocalDateTime.now());
        activity.setUpdatedAt(LocalDateTime.now());
        seatActivityMapper.insert(activity);

        for (SeatActivityCreateRequest.RuleItem ruleItem : request.getRules()) {
            SeatActivityRule rule = new SeatActivityRule();
            rule.setRuleId(snowflakeIdUtil.nextId());
            rule.setActivityId(activity.getActivityId());
            rule.setMemberLevel(ruleItem.getMemberLevel());
            rule.setGrantCount(ruleItem.getGrantCount());
            rule.setCreatedAt(LocalDateTime.now());
            rule.setUpdatedAt(LocalDateTime.now());
            seatActivityRuleMapper.insert(rule);
        }

        return toActivityResponse(activity);
    }

    @Override
    @Transactional
    public SeatActivityResponse update(Long activityId, SeatActivityCreateRequest request) {
        SeatActivity activity = seatActivityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ErrorCode.SEAT_ACTIVITY_NOT_FOUND);
        }
        activity.setName(request.getName());
        activity.setActivityType(request.getActivityType());
        activity.setStartDate(request.getStartDate());
        activity.setEndDate(request.getEndDate());
        activity.setDescription(request.getDescription());
        activity.setUpdatedAt(LocalDateTime.now());
        seatActivityMapper.updateById(activity);

        seatActivityRuleMapper.delete(
                new LambdaQueryWrapper<SeatActivityRule>().eq(SeatActivityRule::getActivityId, activityId));

        for (SeatActivityCreateRequest.RuleItem ruleItem : request.getRules()) {
            SeatActivityRule rule = new SeatActivityRule();
            rule.setRuleId(snowflakeIdUtil.nextId());
            rule.setActivityId(activity.getActivityId());
            rule.setMemberLevel(ruleItem.getMemberLevel());
            rule.setGrantCount(ruleItem.getGrantCount());
            rule.setCreatedAt(LocalDateTime.now());
            rule.setUpdatedAt(LocalDateTime.now());
            seatActivityRuleMapper.insert(rule);
        }

        return toActivityResponse(activity);
    }

    @Override
    public SeatActivityResponse getDetail(Long activityId) {
        SeatActivity activity = seatActivityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ErrorCode.SEAT_ACTIVITY_NOT_FOUND);
        }
        return toActivityResponse(activity);
    }

    @Override
    public PageResult<SeatActivityResponse> queryPage(Integer page, Integer size, String keyword, Integer activityType, Integer status) {
        LambdaQueryWrapper<SeatActivity> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.like(SeatActivity::getName, keyword);
        }
        if (activityType != null) {
            wrapper.eq(SeatActivity::getActivityType, activityType);
        }
        if (status != null) {
            wrapper.eq(SeatActivity::getStatus, status);
        }
        wrapper.orderByDesc(SeatActivity::getCreatedAt);
        Page<SeatActivity> p = new Page<>(page != null ? page : 1, size != null ? size : 20);
        Page<SeatActivity> result = seatActivityMapper.selectPage(p, wrapper);
        List<SeatActivityResponse> records = result.getRecords().stream()
                .map(this::toActivityResponse)
                .collect(Collectors.toList());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    @Transactional
    public void delete(Long activityId) {
        SeatActivity activity = seatActivityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ErrorCode.SEAT_ACTIVITY_NOT_FOUND);
        }
        seatActivityRuleMapper.delete(
                new LambdaQueryWrapper<SeatActivityRule>().eq(SeatActivityRule::getActivityId, activityId));
        seatActivityMapper.deleteById(activityId);
    }

    @Override
    @Transactional
    public void publish(Long activityId) {
        SeatActivity activity = seatActivityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ErrorCode.SEAT_ACTIVITY_NOT_FOUND);
        }
        activity.setStatus(ActivityStatusEnum.IN_PROGRESS.getCode());
        activity.setUpdatedAt(LocalDateTime.now());
        seatActivityMapper.updateById(activity);
    }

    @Override
    @Transactional
    public void cancel(Long activityId) {
        SeatActivity activity = seatActivityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ErrorCode.SEAT_ACTIVITY_NOT_FOUND);
        }
        activity.setStatus(ActivityStatusEnum.CANCELLED.getCode());
        activity.setUpdatedAt(LocalDateTime.now());
        seatActivityMapper.updateById(activity);
    }

    @Override
    @Transactional
    public void grant(Long activityId, SeatGrantRequest request) {
        SeatActivity activity = seatActivityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ErrorCode.SEAT_ACTIVITY_NOT_FOUND);
        }
        if (activity.getStatus() != ActivityStatusEnum.IN_PROGRESS.getCode()) {
            throw new BusinessException(ErrorCode.SEAT_ACTIVITY_EXPIRED);
        }
        LocalDate today = LocalDate.now();
        if (today.isBefore(activity.getStartDate()) || today.isAfter(activity.getEndDate())) {
            throw new BusinessException(ErrorCode.SEAT_ACTIVITY_EXPIRED);
        }

        Member member = memberMapper.selectById(request.getMemberId());
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }

        List<SeatActivityRule> rules = seatActivityRuleMapper.selectList(
                new LambdaQueryWrapper<SeatActivityRule>()
                        .eq(SeatActivityRule::getActivityId, activityId)
                        .eq(SeatActivityRule::getMemberLevel, member.getLevel()));
        if (rules.isEmpty()) {
            throw new BusinessException(400, "该会员等级不在此活动规则范围内");
        }
        SeatActivityRule matchedRule = rules.get(0);

        Long operatorId = securityUtil.getCurrentUserId();
        SeatGrantRecord grantRecord = new SeatGrantRecord();
        grantRecord.setGrantId(snowflakeIdUtil.nextId());
        grantRecord.setMemberId(member.getMemberId());
        grantRecord.setStoreId(member.getStoreId());
        grantRecord.setActivityId(activityId);
        grantRecord.setGrantType(request.getGrantType());
        grantRecord.setGrantCount(request.getGrantCount());
        grantRecord.setUsedCount(0);
        grantRecord.setExpiredAt(request.getExpiredAt());
        grantRecord.setStatus(1);
        grantRecord.setRemark(request.getRemark());
        grantRecord.setGrantedBy(operatorId);
        grantRecord.setCreatedAt(LocalDateTime.now());
        grantRecord.setUpdatedAt(LocalDateTime.now());
        seatGrantRecordMapper.insert(grantRecord);

        log.info("Granted {} seats to member {} from activity {}", request.getGrantCount(), member.getMemberId(), activityId);
    }

    @Override
    public PageResult<SeatGrantRecordResponse> queryGrantRecords(Integer page, Integer size, Long memberId, Long activityId) {
        LambdaQueryWrapper<SeatGrantRecord> wrapper = new LambdaQueryWrapper<>();
        if (memberId != null) {
            wrapper.eq(SeatGrantRecord::getMemberId, memberId);
        }
        if (activityId != null) {
            wrapper.eq(SeatGrantRecord::getActivityId, activityId);
        }
        wrapper.orderByDesc(SeatGrantRecord::getCreatedAt);
        Page<SeatGrantRecord> p = new Page<>(page != null ? page : 1, size != null ? size : 20);
        Page<SeatGrantRecord> result = seatGrantRecordMapper.selectPage(p, wrapper);
        List<SeatGrantRecordResponse> records = result.getRecords().stream()
                .map(this::toGrantRecordResponse)
                .collect(Collectors.toList());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public SeatGrantRecordResponse getGrantRecordDetail(Long grantId) {
        SeatGrantRecord record = seatGrantRecordMapper.selectById(grantId);
        if (record == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return toGrantRecordResponse(record);
    }

    @Override
    @Transactional
    public SeatLockRecord lockSeats(Long memberId, Long scheduleId, Integer lockType, Integer lockCount, String remark) {
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        Long operatorId = securityUtil.getCurrentUserId();
        SeatLockRecord lockRecord = new SeatLockRecord();
        lockRecord.setLockId(snowflakeIdUtil.nextId());
        lockRecord.setMemberId(memberId);
        lockRecord.setStoreId(member.getStoreId());
        lockRecord.setScheduleId(scheduleId);
        lockRecord.setLockType(lockType);
        lockRecord.setLockCount(lockCount);
        lockRecord.setLockedAt(LocalDateTime.now());
        lockRecord.setStatus(1);
        lockRecord.setRemark(remark);
        lockRecord.setLockedBy(operatorId);
        lockRecord.setCreatedAt(LocalDateTime.now());
        lockRecord.setUpdatedAt(LocalDateTime.now());
        seatLockRecordMapper.insert(lockRecord);
        return lockRecord;
    }

    @Override
    @Transactional
    public void releaseLock(Long lockId) {
        SeatLockRecord lockRecord = seatLockRecordMapper.selectById(lockId);
        if (lockRecord == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        lockRecord.setStatus(0);
        lockRecord.setReleasedAt(LocalDateTime.now());
        lockRecord.setUpdatedAt(LocalDateTime.now());
        seatLockRecordMapper.updateById(lockRecord);
    }

    private SeatActivityResponse toActivityResponse(SeatActivity activity) {
        SeatActivityResponse resp = new SeatActivityResponse();
        resp.setActivityId(activity.getActivityId());
        resp.setStoreId(activity.getStoreId());
        resp.setName(activity.getName());
        resp.setActivityType(activity.getActivityType());
        resp.setStartDate(activity.getStartDate());
        resp.setEndDate(activity.getEndDate());
        resp.setDescription(activity.getDescription());
        resp.setStatus(activity.getStatus());
        resp.setCreatedAt(activity.getCreatedAt());

        List<SeatActivityRule> rules = seatActivityRuleMapper.selectList(
                new LambdaQueryWrapper<SeatActivityRule>()
                        .eq(SeatActivityRule::getActivityId, activity.getActivityId()));
        resp.setRules(rules.stream().map(rule -> {
            SeatActivityResponse.RuleItem item = new SeatActivityResponse.RuleItem();
            item.setRuleId(rule.getRuleId());
            item.setMemberLevel(rule.getMemberLevel());
            item.setGrantCount(rule.getGrantCount());
            return item;
        }).collect(Collectors.toList()));

        if (activity.getCreatedBy() != null) {
            SysUser creator = sysUserMapper.selectById(activity.getCreatedBy());
            if (creator != null) {
                resp.setCreatedByName(creator.getRealName());
            }
        }
        return resp;
    }

    private SeatGrantRecordResponse toGrantRecordResponse(SeatGrantRecord record) {
        SeatGrantRecordResponse resp = new SeatGrantRecordResponse();
        resp.setGrantId(record.getGrantId());
        resp.setMemberId(record.getMemberId());
        resp.setGrantType(record.getGrantType());
        resp.setGrantCount(record.getGrantCount());
        resp.setUsedCount(record.getUsedCount());
        resp.setExpiredAt(record.getExpiredAt());
        resp.setStatus(record.getStatus());
        resp.setRemark(record.getRemark());
        resp.setCreatedAt(record.getCreatedAt());

        if (record.getMemberId() != null) {
            Member member = memberMapper.selectById(record.getMemberId());
            if (member != null) {
                resp.setMemberName(member.getName());
            }
        }
        if (record.getActivityId() != null) {
            SeatActivity activity = seatActivityMapper.selectById(record.getActivityId());
            if (activity != null) {
                resp.setActivityName(activity.getName());
            }
        }
        if (record.getGrantedBy() != null) {
            SysUser grantedBy = sysUserMapper.selectById(record.getGrantedBy());
            if (grantedBy != null) {
                resp.setGrantedByName(grantedBy.getRealName());
            }
        }
        return resp;
    }
}

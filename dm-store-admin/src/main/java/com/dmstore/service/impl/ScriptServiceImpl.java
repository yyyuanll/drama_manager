package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.CharacterItem;
import com.dmstore.dto.request.ScriptCreateRequest;
import com.dmstore.dto.request.ScriptQueryRequest;
import com.dmstore.dto.response.CharacterResponse;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.ScriptDetailResponse;
import com.dmstore.dto.response.ScriptResponse;
import com.dmstore.entity.Script;
import com.dmstore.entity.ScriptCharacter;
import com.dmstore.entity.SysUser;
import com.dmstore.enums.ScriptStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.ScriptCharacterMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.ScriptService;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ScriptServiceImpl implements ScriptService {

    private final ScriptMapper scriptMapper;
    private final ScriptCharacterMapper scriptCharacterMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil = new SnowflakeIdUtil();

    @Override
    public ScriptDetailResponse create(ScriptCreateRequest request) {
        Long storeId = getCurrentStoreId();
        Script script = new Script();
        script.setStoreId(storeId);
        fillScriptFromRequest(script, request);
        script.setStatus(ScriptStatusEnum.ACTIVE.getCode());
        script.setCreatedAt(LocalDateTime.now());
        script.setUpdatedAt(LocalDateTime.now());
        scriptMapper.insert(script);
        if (request.getCharacters() != null) {
            syncCharacters(script.getScriptId(), storeId, request.getCharacters());
        }
        return toDetailResponse(script);
    }

    @Override
    public ScriptDetailResponse update(Long scriptId, ScriptCreateRequest request) {
        Script script = getScriptByIdAndStore(scriptId);
        fillScriptFromRequest(script, request);
        script.setUpdatedAt(LocalDateTime.now());
        scriptMapper.updateById(script);
        if (request.getCharacters() != null) {
            syncCharacters(scriptId, script.getStoreId(), request.getCharacters());
        }
        return toDetailResponse(script);
    }

    @Override
    public ScriptDetailResponse getById(Long scriptId) {
        Script script = getScriptByIdAndStore(scriptId);
        return toDetailResponse(script);
    }

    @Override
    public PageResult<ScriptResponse> list(ScriptQueryRequest request) {
        Long storeId = getCurrentStoreId();
        LambdaQueryWrapper<Script> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Script::getStoreId, storeId);

        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(w -> w.like(Script::getName, request.getKeyword())
                    .or().like(Script::getPublisher, request.getKeyword())
                    .or().like(Script::getAuthor, request.getKeyword())
                    .or().like(Script::getDescription, request.getKeyword()));
        }
        if (request.getType() != null) {
            wrapper.eq(Script::getType, request.getType());
        }
        if (request.getStatus() != null) {
            wrapper.eq(Script::getStatus, request.getStatus());
        }
        if (request.getDifficulty() != null) {
            wrapper.eq(Script::getDifficulty, request.getDifficulty());
        }
        wrapper.orderByDesc(Script::getCreatedAt);

        Page<Script> page = new Page<>(request.getPage(), request.getSize());
        Page<Script> result = scriptMapper.selectPage(page, wrapper);

        List<ScriptResponse> records = result.getRecords().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());

        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public void delete(Long scriptId) {
        Script script = getScriptByIdAndStore(scriptId);
        scriptMapper.deleteById(script.getScriptId());
    }

    @Override
    public void enable(Long scriptId) {
        Script script = getScriptByIdAndStore(scriptId);
        script.setStatus(ScriptStatusEnum.ACTIVE.getCode());
        script.setUpdatedAt(LocalDateTime.now());
        scriptMapper.updateById(script);
    }

    @Override
    public void disable(Long scriptId) {
        Script script = getScriptByIdAndStore(scriptId);
        script.setStatus(ScriptStatusEnum.DISABLED.getCode());
        script.setUpdatedAt(LocalDateTime.now());
        scriptMapper.updateById(script);
    }

    private Script getScriptByIdAndStore(Long scriptId) {
        Long storeId = getCurrentStoreId();
        Script script = scriptMapper.selectById(scriptId);
        if (script == null) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        if (!script.getStoreId().equals(storeId)) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        return script;
    }

    private void fillScriptFromRequest(Script script, ScriptCreateRequest request) {
        script.setName(request.getName());
        script.setType(request.getType());
        script.setDifficulty(request.getDifficulty());
        script.setDurationHours(request.getDurationHours());
        script.setPlayerMin(request.getPlayerMin());
        script.setPlayerMax(request.getPlayerMax());
        // 如果提供了角色列表，从角色列表推导人数
        if (request.getCharacters() != null && !request.getCharacters().isEmpty()) {
            script.setLeadCount((int) request.getCharacters().stream().filter(c -> c.getRoleType() == 1).count());
            script.setSupportCount((int) request.getCharacters().stream().filter(c -> c.getRoleType() == 2).count());
            script.setCameoCount((int) request.getCharacters().stream().filter(c -> c.getRoleType() == 3).count());
        } else {
            script.setLeadCount(request.getLeadCount());
            script.setSupportCount(request.getSupportCount());
            script.setCameoCount(request.getCameoCount());
        }
        script.setLeadPay(request.getLeadPay() != null ? MoneyUtil.yuanToCents(request.getLeadPay()) : null);
        script.setSupportPay(request.getSupportPay() != null ? MoneyUtil.yuanToCents(request.getSupportPay()) : null);
        script.setCameoPay(request.getCameoPay() != null ? MoneyUtil.yuanToCents(request.getCameoPay()) : null);
        script.setPurchaseCost(request.getPurchaseCost() != null ? MoneyUtil.yuanToCents(request.getPurchaseCost()) : null);
        script.setIsExclusive(request.getIsExclusive());
        script.setCoverUrl(request.getCoverUrl());
        script.setPublisher(request.getPublisher());
        script.setAuthor(request.getAuthor());
        script.setDescription(request.getDescription());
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

    private ScriptResponse toResponse(Script script) {
        ScriptResponse response = new ScriptResponse();
        fillCommonFields(response, script);
        return response;
    }

    private ScriptDetailResponse toDetailResponse(Script script) {
        ScriptDetailResponse response = new ScriptDetailResponse();
        fillCommonFields(response, script);
        return response;
    }

    private void fillCommonFields(ScriptResponse response, Script script) {
        response.setScriptId(script.getScriptId());
        response.setStoreId(script.getStoreId());
        response.setName(script.getName());
        response.setType(script.getType());
        response.setDifficulty(script.getDifficulty());
        response.setDurationHours(script.getDurationHours());
        response.setPlayerMin(script.getPlayerMin());
        response.setPlayerMax(script.getPlayerMax());
        response.setLeadCount(script.getLeadCount());
        response.setSupportCount(script.getSupportCount());
        response.setCameoCount(script.getCameoCount());
        response.setLeadPay(script.getLeadPay() != null ? MoneyUtil.centsToYuanStr(script.getLeadPay()) : null);
        response.setSupportPay(script.getSupportPay() != null ? MoneyUtil.centsToYuanStr(script.getSupportPay()) : null);
        response.setCameoPay(script.getCameoPay() != null ? MoneyUtil.centsToYuanStr(script.getCameoPay()) : null);
        response.setPurchaseCost(script.getPurchaseCost() != null ? MoneyUtil.centsToYuanStr(script.getPurchaseCost()) : null);
        response.setIsExclusive(script.getIsExclusive());
        response.setCoverUrl(script.getCoverUrl());
        response.setPublisher(script.getPublisher());
        response.setAuthor(script.getAuthor());
        response.setDescription(script.getDescription());
        response.setStatus(script.getStatus());
        response.setCharacters(loadCharacters(script.getScriptId()));
        response.setCreatedAt(script.getCreatedAt());
        response.setUpdatedAt(script.getUpdatedAt());
    }

    private void syncCharacters(Long scriptId, Long storeId, List<CharacterItem> items) {
        // 软删除现有角色不在新列表中的
        LambdaQueryWrapper<ScriptCharacter> existingWrapper = new LambdaQueryWrapper<>();
        existingWrapper.eq(ScriptCharacter::getScriptId, scriptId);
        List<ScriptCharacter> existing = scriptCharacterMapper.selectList(existingWrapper);

        Set<Long> keepIds = items.stream()
                .map(CharacterItem::getCharacterId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        for (ScriptCharacter ec : existing) {
            if (!keepIds.contains(ec.getCharacterId())) {
                scriptCharacterMapper.deleteById(ec.getCharacterId());
            }
        }

        // 更新或新增角色
        int order = 0;
        for (CharacterItem item : items) {
            if (item.getCharacterId() != null && keepIds.contains(item.getCharacterId())) {
                ScriptCharacter sc = scriptCharacterMapper.selectById(item.getCharacterId());
                if (sc != null) {
                    sc.setName(item.getName());
                    sc.setRoleType(item.getRoleType());
                    sc.setSortOrder(item.getSortOrder() != null ? item.getSortOrder() : order);
                    sc.setUpdatedAt(LocalDateTime.now());
                    scriptCharacterMapper.updateById(sc);
                }
            } else {
                ScriptCharacter sc = new ScriptCharacter();
                sc.setCharacterId(snowflakeIdUtil.nextId());
                sc.setScriptId(scriptId);
                sc.setStoreId(storeId);
                sc.setName(item.getName());
                sc.setRoleType(item.getRoleType());
                sc.setSortOrder(item.getSortOrder() != null ? item.getSortOrder() : order);
                sc.setCreatedAt(LocalDateTime.now());
                sc.setUpdatedAt(LocalDateTime.now());
                scriptCharacterMapper.insert(sc);
            }
            order++;
        }
    }

    private List<CharacterResponse> loadCharacters(Long scriptId) {
        LambdaQueryWrapper<ScriptCharacter> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScriptCharacter::getScriptId, scriptId)
                .orderByAsc(ScriptCharacter::getSortOrder);
        return scriptCharacterMapper.selectList(wrapper).stream().map(sc -> {
            CharacterResponse rsp = new CharacterResponse();
            rsp.setCharacterId(sc.getCharacterId());
            rsp.setScriptId(sc.getScriptId());
            rsp.setName(sc.getName());
            rsp.setRoleType(sc.getRoleType());
            rsp.setRoleTypeName(roleTypeName(sc.getRoleType()));
            rsp.setSortOrder(sc.getSortOrder());
            return rsp;
        }).collect(Collectors.toList());
    }

    private static String roleTypeName(Integer roleType) {
        if (roleType == null) return null;
        switch (roleType) {
            case 1: return "主角";
            case 2: return "配角";
            case 3: return "客串";
            default: return "未知";
        }
    }
}

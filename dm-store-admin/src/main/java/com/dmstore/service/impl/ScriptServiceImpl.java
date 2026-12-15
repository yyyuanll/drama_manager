package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.CharacterItem;
import com.dmstore.dto.request.NightShiftConfigRequest;
import com.dmstore.dto.request.ScriptCreateRequest;
import com.dmstore.dto.request.ScriptQueryRequest;
import com.dmstore.dto.response.CharacterResponse;
import com.dmstore.dto.response.NightShiftConfigResponse;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.ScriptDetailResponse;
import com.dmstore.dto.response.ScriptResponse;
import com.dmstore.entity.DmSkill;
import com.dmstore.entity.NightShiftConfig;
import com.dmstore.entity.NightShiftOverride;
import com.dmstore.entity.Schedule;
import com.dmstore.entity.Script;
import com.dmstore.entity.ScriptCharacter;
import com.dmstore.entity.Store;
import com.dmstore.enums.ScriptStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmSkillMapper;
import com.dmstore.mapper.NightShiftConfigMapper;
import com.dmstore.mapper.NightShiftOverrideMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.ScriptCharacterMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.service.ScriptService;
import com.dmstore.service.support.NightAllowanceCalculator;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ScriptServiceImpl implements ScriptService {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final ScriptMapper scriptMapper;
    private final ScriptCharacterMapper scriptCharacterMapper;
    private final NightShiftConfigMapper nightShiftConfigMapper;
    private final NightShiftOverrideMapper nightShiftOverrideMapper;
    private final DmSkillMapper dmSkillMapper;
    private final ScheduleMapper scheduleMapper;
    private final StoreMapper storeMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;
    private final NightAllowanceCalculator nightAllowanceCalculator;
    private final Clock clock;

    @Override
    @Transactional
    public ScriptDetailResponse create(ScriptCreateRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);

        validateBasic(request);
        if (request.getCharacters() == null || request.getCharacters().isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "新建剧本必须至少配置一个角色");
        }
        if (request.getNightConfig() == null) {
            throw new BusinessException(ErrorCode.NIGHT_RULE_INVALID.getCode(), "新建剧本必须配置三档修仙规则");
        }
        validateCharacters(request.getCharacters(), false);
        int[] fees = nightAllowanceCalculator.validateConfigAndConvert(request.getNightConfig());

        LocalDateTime now = LocalDateTime.now(clock);
        Script script = new Script();
        script.setScriptId(snowflakeIdUtil.nextId());
        script.setStoreId(storeId);
        fillBasicFields(script, request);
        int[] counts = countRoles(request.getCharacters());
        script.setLeadCount(counts[0]);
        script.setSupportCount(counts[1]);
        script.setCameoCount(counts[2]);
        script.setStatus(ScriptStatusEnum.ACTIVE.getCode());
        script.setRowVersion(0);
        script.setCreatedAt(now);
        script.setUpdatedAt(now);
        scriptMapper.insert(script);

        insertCharacters(script.getScriptId(), storeId, request.getCharacters(), now);

        NightShiftConfigRequest nc = request.getNightConfig();
        NightShiftConfig config = new NightShiftConfig();
        config.setConfigId(snowflakeIdUtil.nextId());
        config.setStoreId(storeId);
        config.setScriptId(script.getScriptId());
        applyConfig(config, nc, fees);
        config.setCreatedAt(now);
        config.setUpdatedAt(now);
        nightShiftConfigMapper.insert(config);

        return toDetailResponse(script, loadCharacters(script.getScriptId()), config);
    }

    @Override
    @Transactional
    public ScriptDetailResponse update(Long scriptId, ScriptCreateRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);
        Script script = scriptMapper.lockById(storeId, scriptId);
        if (script == null) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        if (request.getRowVersion() == null || !request.getRowVersion().equals(script.getRowVersion())) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(),
                    "剧本已被修改，请刷新后重试（当前版本：" + script.getRowVersion() + "）");
        }
        validateBasic(request);

        List<ScriptCharacter> existing = loadCharacters(scriptId);
        Map<Long, ScriptCharacter> existingMap = existing.stream()
                .collect(Collectors.toMap(ScriptCharacter::getCharacterId, c -> c));

        List<CharacterItem> items = request.getCharacters();
        List<Long> futureAffectedCharIds = new ArrayList<>();
        Map<Long, ScriptCharacter> updates = new HashMap<>();
        List<CharacterItem> newItems = new ArrayList<>();

        if (items != null) {
            if (items.isEmpty()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色列表不能为空，删除全部角色请删除剧本");
            }
            validateCharacters(items, true);
            Set<Long> submittedIds = new HashSet<>();
            for (CharacterItem item : items) {
                if (item.getCharacterId() != null) {
                    if (!submittedIds.add(item.getCharacterId())) {
                        throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                                "角色ID重复：" + item.getCharacterId());
                    }
                    ScriptCharacter old = existingMap.get(item.getCharacterId());
                    if (old == null) {
                        throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                                "角色不属于当前剧本或已删除：" + item.getCharacterId());
                    }
                    updates.put(old.getCharacterId(), old);
                    if (!Objects.equals(old.getRoleType(), item.getRoleType())) {
                        futureAffectedCharIds.add(old.getCharacterId());
                    }
                } else {
                    newItems.add(item);
                }
            }
            for (ScriptCharacter old : existing) {
                if (!submittedIds.contains(old.getCharacterId())) {
                    futureAffectedCharIds.add(old.getCharacterId());
                }
            }
            if (!futureAffectedCharIds.isEmpty()) {
                List<Schedule> future = scheduleMapper.selectFutureSchedulesByCharacterIds(
                        storeId, futureAffectedCharIds, LocalDateTime.now(clock));
                if (!future.isEmpty()) {
                    String dates = future.stream()
                            .map(s -> String.valueOf(s.getScheduleId()))
                            .distinct().collect(Collectors.joining(","));
                    throw new BusinessException(ErrorCode.INVALID_ASSIGNMENT.getCode(),
                            "角色已被未结束场次引用（排班ID: " + dates + "），请先调整这些场次");
                }
            }
        }

        int[] fees = null;
        if (request.getNightConfig() != null) {
            fees = nightAllowanceCalculator.validateConfigAndConvert(request.getNightConfig());
        }

        LocalDateTime now = LocalDateTime.now(clock);
        LambdaUpdateWrapper<Script> uw = new LambdaUpdateWrapper<>();
        uw.eq(Script::getScriptId, scriptId)
                .eq(Script::getStoreId, storeId)
                .eq(Script::getRowVersion, request.getRowVersion())
                .set(Script::getName, request.getName().trim())
                .set(Script::getType, request.getType())
                .set(Script::getDifficulty, request.getDifficulty())
                .set(Script::getDurationHours, request.getDurationHours())
                .set(Script::getPlayerMin, request.getPlayerMin())
                .set(Script::getPlayerMax, request.getPlayerMax())
                .set(Script::getPurchaseCost, toPurchaseCostCents(request.getPurchaseCost()))
                .set(Script::getIsExclusive, Boolean.TRUE.equals(request.getIsExclusive()))
                .set(Script::getCoverUrl, request.getCoverUrl())
                .set(Script::getPublisher, request.getPublisher())
                .set(Script::getAuthor, request.getAuthor())
                .set(Script::getDescription, request.getDescription())
                .set(Script::getUpdatedAt, now)
                .setSql("row_version = row_version + 1");
        if (items != null) {
            int[] counts = countRoles(items);
            uw.set(Script::getLeadCount, counts[0])
                    .set(Script::getSupportCount, counts[1])
                    .set(Script::getCameoCount, counts[2]);
        }
        int updated = scriptMapper.update(null, uw);
        if (updated != 1) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "剧本已被修改，请刷新后重试");
        }

        if (items != null) {
            Set<Long> keepIds = items.stream().map(CharacterItem::getCharacterId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            for (ScriptCharacter old : existing) {
                if (!keepIds.contains(old.getCharacterId())) {
                    scriptCharacterMapper.deleteById(old.getCharacterId());
                    dmSkillMapper.delete(new LambdaQueryWrapper<DmSkill>()
                            .eq(DmSkill::getSkillType, 3)
                            .eq(DmSkill::getCharacterId, old.getCharacterId()));
                }
            }
            for (CharacterItem item : items) {
                if (item.getCharacterId() != null) {
                    ScriptCharacter old = existingMap.get(item.getCharacterId());
                    boolean changed = !Objects.equals(old.getName(), item.getName().trim())
                            || !Objects.equals(old.getRoleType(), item.getRoleType())
                            || !Objects.equals(old.getSortOrder(), resolveSortOrder(item, old.getSortOrder()))
                            || !Objects.equals(old.getRolePayCents(), nightAllowanceCalculator.toCentsStrict(item.getRolePay()))
                            || !Objects.equals(Boolean.TRUE.equals(old.getNightEligible()), item.getNightEligible())
                            || (item.getAttrs() != null && !Objects.equals(old.getAttrs(), serializeAttrs(item.getAttrs())));
                    if (!changed) {
                        continue;
                    }
                    long sortOrder = resolveSortOrder(item, old.getSortOrder());
                    scriptCharacterMapper.update(null, new LambdaUpdateWrapper<ScriptCharacter>()
                            .eq(ScriptCharacter::getCharacterId, old.getCharacterId())
                            .eq(ScriptCharacter::getScriptId, scriptId)
                            .set(ScriptCharacter::getName, item.getName().trim())
                            .set(ScriptCharacter::getRoleType, item.getRoleType())
                            .set(ScriptCharacter::getSortOrder, (int) sortOrder)
                            .set(ScriptCharacter::getRolePayCents, nightAllowanceCalculator.toCentsStrict(item.getRolePay()))
                            .set(ScriptCharacter::getNightEligible, item.getNightEligible())
                            .set(item.getAttrs() != null, ScriptCharacter::getAttrs, serializeAttrs(item.getAttrs()))
                            .set(ScriptCharacter::getUpdatedAt, now));
                }
            }
            insertCharacters(scriptId, storeId, newItems, now);
        }

        NightShiftConfig existingConfig = findConfig(storeId, scriptId);
        if (fees != null) {
            if (existingConfig != null) {
                applyConfig(existingConfig, request.getNightConfig(), fees);
                existingConfig.setUpdatedAt(now);
                nightShiftConfigMapper.update(null, new LambdaUpdateWrapper<NightShiftConfig>()
                        .eq(NightShiftConfig::getConfigId, existingConfig.getConfigId())
                        .set(NightShiftConfig::getTier1Start, existingConfig.getTier1Start())
                        .set(NightShiftConfig::getTier1End, existingConfig.getTier1End())
                        .set(NightShiftConfig::getTier1Amount, existingConfig.getTier1Amount())
                        .set(NightShiftConfig::getTier2Start, existingConfig.getTier2Start())
                        .set(NightShiftConfig::getTier2End, existingConfig.getTier2End())
                        .set(NightShiftConfig::getTier2Amount, existingConfig.getTier2Amount())
                        .set(NightShiftConfig::getTier3Start, existingConfig.getTier3Start())
                        .set(NightShiftConfig::getTier3End, existingConfig.getTier3End())
                        .set(NightShiftConfig::getTier3Amount, existingConfig.getTier3Amount())
                        .set(NightShiftConfig::getRemark, existingConfig.getRemark())
                        .set(NightShiftConfig::getUpdatedAt, now));
            } else {
                existingConfig = new NightShiftConfig();
                existingConfig.setConfigId(snowflakeIdUtil.nextId());
                existingConfig.setStoreId(storeId);
                existingConfig.setScriptId(scriptId);
                applyConfig(existingConfig, request.getNightConfig(), fees);
                existingConfig.setCreatedAt(now);
                existingConfig.setUpdatedAt(now);
                nightShiftConfigMapper.insert(existingConfig);
            }
        }

        Script fresh = scriptMapper.selectById(scriptId);
        return toDetailResponse(fresh, loadCharacters(scriptId), existingConfig);
    }

    @Override
    public ScriptDetailResponse getById(Long scriptId) {
        Script script = getScriptByIdAndStore(scriptId);
        return toDetailResponse(script, loadCharacters(scriptId), findConfig(script.getStoreId(), scriptId));
    }

    @Override
    public PageResult<ScriptResponse> list(ScriptQueryRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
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

        List<Script> records = result.getRecords();
        Map<Long, List<ScriptCharacter>> charMap = Collections.emptyMap();
        Map<Long, NightShiftConfig> configMap = Collections.emptyMap();
        if (!records.isEmpty()) {
            List<Long> ids = records.stream().map(Script::getScriptId).collect(Collectors.toList());
            charMap = scriptCharacterMapper.selectList(new LambdaQueryWrapper<ScriptCharacter>()
                            .in(ScriptCharacter::getScriptId, ids)
                            .orderByAsc(ScriptCharacter::getSortOrder))
                    .stream().collect(Collectors.groupingBy(ScriptCharacter::getScriptId));
            configMap = nightShiftConfigMapper.selectList(new LambdaQueryWrapper<NightShiftConfig>()
                            .eq(NightShiftConfig::getStoreId, storeId)
                            .in(NightShiftConfig::getScriptId, ids))
                    .stream().collect(Collectors.toMap(NightShiftConfig::getScriptId, c -> c, (a, b) -> a));
        }
        Map<Long, List<ScriptCharacter>> finalCharMap = charMap;
        Map<Long, NightShiftConfig> finalConfigMap = configMap;
        List<ScriptResponse> list = records.stream().map(script -> {
            ScriptResponse rsp = toResponse(script, finalCharMap.getOrDefault(script.getScriptId(), Collections.emptyList()),
                    finalConfigMap.get(script.getScriptId()));
            rsp.setCharacters(null);
            return rsp;
        }).collect(Collectors.toList());

        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), list);
    }

    @Override
    @Transactional
    public void delete(Long scriptId) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);
        Script script = scriptMapper.lockById(storeId, scriptId);
        if (script == null) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        List<ScriptCharacter> chars = loadCharacters(scriptId);
        scriptMapper.deleteById(scriptId);
        scriptCharacterMapper.delete(new LambdaQueryWrapper<ScriptCharacter>()
                .eq(ScriptCharacter::getScriptId, scriptId));
        nightShiftConfigMapper.delete(new LambdaQueryWrapper<NightShiftConfig>()
                .eq(NightShiftConfig::getStoreId, storeId)
                .eq(NightShiftConfig::getScriptId, scriptId));
        nightShiftOverrideMapper.delete(new LambdaQueryWrapper<NightShiftOverride>()
                .eq(NightShiftOverride::getStoreId, storeId)
                .eq(NightShiftOverride::getScriptId, scriptId));
        if (!chars.isEmpty()) {
            List<Long> charIds = chars.stream().map(ScriptCharacter::getCharacterId).collect(Collectors.toList());
            dmSkillMapper.delete(new LambdaQueryWrapper<DmSkill>()
                    .eq(DmSkill::getSkillType, 3)
                    .in(DmSkill::getCharacterId, charIds));
        }
    }

    @Override
    public void enable(Long scriptId) {
        updateStatus(scriptId, ScriptStatusEnum.ACTIVE.getCode());
    }

    @Override
    public void disable(Long scriptId) {
        updateStatus(scriptId, ScriptStatusEnum.DISABLED.getCode());
    }

    private void updateStatus(Long scriptId, int status) {
        Long storeId = securityUtil.getCurrentStoreId();
        Script script = getScriptByIdAndStore(scriptId);
        script.setStatus(status);
        script.setUpdatedAt(LocalDateTime.now(clock));
        scriptMapper.updateById(script);
    }

    // ========== 内部方法 ==========

    private Script getScriptByIdAndStore(Long scriptId) {
        Long storeId = securityUtil.getCurrentStoreId();
        Script script = scriptMapper.selectById(scriptId);
        if (script == null || !Objects.equals(script.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        return script;
    }

    private NightShiftConfig findConfig(Long storeId, Long scriptId) {
        return nightShiftConfigMapper.selectOne(new LambdaQueryWrapper<NightShiftConfig>()
                .eq(NightShiftConfig::getStoreId, storeId)
                .eq(NightShiftConfig::getScriptId, scriptId));
    }

    private void fillBasicFields(Script script, ScriptCreateRequest request) {
        script.setName(request.getName().trim());
        script.setType(request.getType());
        script.setDifficulty(request.getDifficulty());
        script.setDurationHours(request.getDurationHours());
        script.setPlayerMin(request.getPlayerMin());
        script.setPlayerMax(request.getPlayerMax());
        script.setPurchaseCost(toPurchaseCostCents(request.getPurchaseCost()));
        script.setIsExclusive(Boolean.TRUE.equals(request.getIsExclusive()));
        script.setCoverUrl(request.getCoverUrl());
        script.setPublisher(request.getPublisher());
        script.setAuthor(request.getAuthor());
        script.setDescription(request.getDescription());
    }

    private void validateBasic(ScriptCreateRequest request) {
        String name = request.getName() != null ? request.getName().trim() : "";
        if (name.isEmpty() || name.length() > 50) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "剧本名称长度需为1~50个字符");
        }
        if (request.getPlayerMin() > request.getPlayerMax()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "最少玩家人数不能大于最多玩家人数");
        }
    }

    private void validateCharacters(List<CharacterItem> items, boolean allowIds) {
        Set<String> names = new HashSet<>();
        for (CharacterItem item : items) {
            if (item == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色不能为空");
            }
            String name = item.getName() != null ? item.getName().trim() : "";
            if (name.isEmpty() || name.length() > 100) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色名称长度需为1~100个字符");
            }
            if (item.getRoleType() == null || item.getRoleType() < 1 || item.getRoleType() > 3) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色「" + name + "」类型无效");
            }
            if (item.getRolePay() == null) {
                throw new BusinessException(ErrorCode.ROLE_PRICE_REQUIRED.getCode(),
                        "角色「" + name + "」未配置每场工资");
            }
            if (item.getNightEligible() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                        "角色「" + name + "」缺少参与修仙平分标记");
            }
            nightAllowanceCalculator.toCentsStrict(item.getRolePay());
        }
    }

    private int toPurchaseCostCents(BigDecimal yuan) {
        if (yuan == null) {
            return 0;
        }
        try {
            return MoneyUtil.yuanToCentsStrict(yuan);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "采购成本：" + e.getMessage());
        }
    }

    private static int[] countRoles(List<CharacterItem> items) {
        int lead = 0, support = 0, cameo = 0;
        for (CharacterItem c : items) {
            if (c.getRoleType() == 1) lead++;
            else if (c.getRoleType() == 2) support++;
            else if (c.getRoleType() == 3) cameo++;
        }
        return new int[]{lead, support, cameo};
    }

    private void insertCharacters(Long scriptId, Long storeId, List<CharacterItem> items, LocalDateTime now) {
        int order = 0;
        for (CharacterItem item : items) {
            ScriptCharacter sc = new ScriptCharacter();
            sc.setCharacterId(snowflakeIdUtil.nextId());
            sc.setScriptId(scriptId);
            sc.setStoreId(storeId);
            sc.setName(item.getName().trim());
            sc.setRoleType(item.getRoleType());
            sc.setSortOrder(resolveSortOrder(item, order));
            sc.setAttrs(item.getAttrs() != null ? serializeAttrs(item.getAttrs()) : null);
            sc.setRolePayCents(nightAllowanceCalculator.toCentsStrict(item.getRolePay()));
            sc.setNightEligible(item.getNightEligible());
            sc.setCreatedAt(now);
            sc.setUpdatedAt(now);
            scriptCharacterMapper.insert(sc);
            order++;
        }
    }

    private static int resolveSortOrder(CharacterItem item, Integer fallback) {
        return item.getSortOrder() != null ? item.getSortOrder() : (fallback != null ? fallback : 0);
    }

    private static String serializeAttrs(Map<String, Object> attrs) {
        try {
            return JSON.writeValueAsString(attrs);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色扩展属性格式错误");
        }
    }

    private static Map<String, Object> deserializeAttrs(String attrs) {
        if (!StringUtils.hasText(attrs)) {
            return null;
        }
        try {
            return JSON.readValue(attrs, LinkedHashMap.class);
        } catch (Exception e) {
            return null;
        }
    }

    private void applyConfig(NightShiftConfig config, NightShiftConfigRequest nc, int[] fees) {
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

    private List<ScriptCharacter> loadCharacters(Long scriptId) {
        return scriptCharacterMapper.selectList(new LambdaQueryWrapper<ScriptCharacter>()
                .eq(ScriptCharacter::getScriptId, scriptId)
                .orderByAsc(ScriptCharacter::getSortOrder)
                .orderByAsc(ScriptCharacter::getCharacterId));
    }

    private ScriptResponse toResponse(Script script, List<ScriptCharacter> characters, NightShiftConfig config) {
        ScriptResponse rsp = new ScriptResponse();
        fillCommonFields(rsp, script, characters, config);
        return rsp;
    }

    private ScriptDetailResponse toDetailResponse(Script script, List<ScriptCharacter> characters,
                                                  NightShiftConfig config) {
        ScriptDetailResponse rsp = new ScriptDetailResponse();
        fillCommonFields(rsp, script, characters, config);
        rsp.setCharacters(characters.stream().map(this::toCharacterResponse).collect(Collectors.toList()));
        rsp.setNightConfig(config != null ? toConfigResponse(config, script.getRowVersion()) : null);
        return rsp;
    }

    private void fillCommonFields(ScriptResponse rsp, Script script, List<ScriptCharacter> characters,
                                  NightShiftConfig config) {
        rsp.setScriptId(script.getScriptId());
        rsp.setStoreId(script.getStoreId());
        rsp.setName(script.getName());
        rsp.setType(script.getType());
        rsp.setDifficulty(script.getDifficulty());
        rsp.setDurationHours(script.getDurationHours());
        rsp.setPlayerMin(script.getPlayerMin());
        rsp.setPlayerMax(script.getPlayerMax());
        rsp.setLeadCount(script.getLeadCount());
        rsp.setSupportCount(script.getSupportCount());
        rsp.setCameoCount(script.getCameoCount());
        rsp.setPurchaseCost(MoneyUtil.centsToYuanStr(script.getPurchaseCost() != null ? script.getPurchaseCost() : 0));
        rsp.setIsExclusive(script.getIsExclusive());
        rsp.setCoverUrl(script.getCoverUrl());
        rsp.setPublisher(script.getPublisher());
        rsp.setAuthor(script.getAuthor());
        rsp.setDescription(script.getDescription());
        rsp.setStatus(script.getStatus());
        rsp.setRowVersion(script.getRowVersion());
        rsp.setCreatedAt(script.getCreatedAt());
        rsp.setUpdatedAt(script.getUpdatedAt());

        int charCount = characters != null ? characters.size() : 0;
        int eligibleCount = characters == null ? 0 : (int) characters.stream()
                .filter(c -> Boolean.TRUE.equals(c.getNightEligible())).count();
        rsp.setCharacterCount(charCount);
        rsp.setNightEligibleCount(eligibleCount);
        rsp.setNightConfigured(config != null);

        boolean priceMissing = characters != null && characters.stream()
                .anyMatch(c -> c.getRolePayCents() == null || c.getRolePayCents() < 0);
        String reason = null;
        if (!Objects.equals(script.getStatus(), ScriptStatusEnum.ACTIVE.getCode())) {
            reason = "剧本已停用";
        } else if (charCount == 0) {
            reason = "未配置角色";
        } else if (priceMissing) {
            reason = "角色工资未配置";
        } else if (config == null) {
            reason = "请先配置本剧本的三档修仙规则";
        }
        rsp.setSchedulable(reason == null);
        rsp.setUnschedulableReason(reason);
    }

    private CharacterResponse toCharacterResponse(ScriptCharacter sc) {
        CharacterResponse rsp = new CharacterResponse();
        rsp.setCharacterId(sc.getCharacterId());
        rsp.setScriptId(sc.getScriptId());
        rsp.setName(sc.getName());
        rsp.setRoleType(sc.getRoleType());
        rsp.setRoleTypeName(roleTypeName(sc.getRoleType()));
        rsp.setSortOrder(sc.getSortOrder());
        rsp.setRolePay(sc.getRolePayCents() != null ? MoneyUtil.centsToYuanStr(sc.getRolePayCents()) : null);
        rsp.setNightEligible(Boolean.TRUE.equals(sc.getNightEligible()));
        rsp.setAttrs(deserializeAttrs(sc.getAttrs()));
        return rsp;
    }

    private NightShiftConfigResponse toConfigResponse(NightShiftConfig c, Integer rowVersion) {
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

package com.dmstore.service.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dmstore.entity.DmSkill;
import com.dmstore.mapper.DmSkillMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 排班主角资格计算：
 * - skill_type=2（整本）覆盖本剧本当前所有有效角色（动态解释，不生成派生行）
 * - skill_type=3（具体角色）只覆盖 character_id 对应角色
 * - 两者取并集：整本存在时额外登记具体角色不会缩小整本范围；
 *   具体角色熟练度优先于整本熟练度，仅用于展示与排序，不设最低星级。
 * - skill_type=1 永不参与。
 */
@Component
@RequiredArgsConstructor
public class DmSkillMatcher {

    private final DmSkillMapper dmSkillMapper;

    /**
     * 一次批量读取本剧本对给定有效人员的整本/具体角色技能。
     * 调用前需保证 scriptId 属于当前门店且启用、dmIds 均为本店未删除员工、characterIds 均属于该剧本。
     */
    public List<DmSkill> loadEffectiveSkills(Long storeId, Long scriptId,
                                             Collection<Long> dmIds, Collection<Long> characterIds) {
        if (storeId == null || scriptId == null || dmIds == null || dmIds.isEmpty()
                || characterIds == null || characterIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> dmList = new ArrayList<>(new HashSet<>(dmIds));
        List<Long> charList = new ArrayList<>(new HashSet<>(characterIds));
        List<DmSkill> skills = dmSkillMapper.selectList(new LambdaQueryWrapper<DmSkill>()
                .eq(DmSkill::getRefId, scriptId)
                .in(DmSkill::getDmId, dmList)
                .and(w -> w.eq(DmSkill::getSkillType, 2)
                        .or(x -> x.eq(DmSkill::getSkillType, 3)
                                .in(DmSkill::getCharacterId, charList))));
        if (skills == null || skills.isEmpty()) {
            return Collections.emptyList();
        }
        // 防御性过滤：与查询条件保持一致（避免调用方/mock 返回越界数据）
        Set<Long> dmSet = new HashSet<>(dmList);
        Set<Long> charSet = new HashSet<>(charList);
        List<DmSkill> filtered = new ArrayList<>();
        for (DmSkill s : skills) {
            if (s == null || !Objects.equals(s.getRefId(), scriptId) || !dmSet.contains(s.getDmId())) {
                continue;
            }
            if (Objects.equals(s.getSkillType(), 2)) {
                filtered.add(s);
            } else if (Objects.equals(s.getSkillType(), 3) && charSet.contains(s.getCharacterId())) {
                filtered.add(s);
            }
        }
        return filtered;
    }

    /** 批量加载并构建 角色ID → DM ID → 有效熟练度 映射 */
    public Map<Long, Map<Long, Integer>> loadMatrix(Long storeId, Long scriptId,
                                                    Collection<Long> dmIds, Collection<Long> characterIds) {
        List<DmSkill> skills = loadEffectiveSkills(storeId, scriptId, dmIds, characterIds);
        return buildMatrix(skills, characterIds);
    }

    /**
     * 由技能明细构建 角色ID → DM ID → 有效熟练度。
     * 每个角色使用独立的可变 Map 副本，具体角色熟练度覆盖整本熟练度；按 dmId 去重。
     */
    public Map<Long, Map<Long, Integer>> buildMatrix(List<DmSkill> skills, Collection<Long> characterIds) {
        Map<Long, Map<Long, Integer>> result = new HashMap<>();
        if (characterIds == null || characterIds.isEmpty()) {
            return result;
        }
        Map<Long, Integer> wholeByDm = new HashMap<>();
        Map<Long, Map<Long, Integer>> specificByChar = new HashMap<>();
        if (skills != null) {
            for (DmSkill s : skills) {
                if (s == null || s.getDmId() == null || s.getSkillType() == null) {
                    continue;
                }
                int proficiency = s.getProficiency() != null ? s.getProficiency() : 0;
                if (s.getSkillType() == 2) {
                    wholeByDm.merge(s.getDmId(), proficiency, Math::max);
                } else if (s.getSkillType() == 3 && s.getCharacterId() != null) {
                    specificByChar.computeIfAbsent(s.getCharacterId(), k -> new HashMap<>())
                            .merge(s.getDmId(), proficiency, Math::max);
                }
            }
        }
        for (Long characterId : characterIds) {
            Map<Long, Integer> perDm = new HashMap<>(wholeByDm);
            Map<Long, Integer> specific = specificByChar.get(characterId);
            if (specific != null) {
                perDm.putAll(specific);
            }
            result.put(characterId, perDm);
        }
        return result;
    }

    /** 按移除后的剩余技能集合判断某 DM 是否仍具备某角色资格 */
    public boolean qualifies(List<DmSkill> remainingSkills, Long scriptId, Long dmId, Long characterId) {
        if (scriptId == null || dmId == null || characterId == null) {
            return false;
        }
        List<DmSkill> filtered = new ArrayList<>();
        if (remainingSkills != null) {
            for (DmSkill s : remainingSkills) {
                if (s == null || s.getDmId() == null) {
                    continue;
                }
                if (!Objects.equals(s.getDmId(), dmId)) {
                    continue;
                }
                if (!Objects.equals(s.getRefId(), scriptId)) {
                    continue;
                }
                if (s.getSkillType() != null && (s.getSkillType() == 2 || s.getSkillType() == 3)) {
                    filtered.add(s);
                }
            }
        }
        Set<Long> chars = new HashSet<>();
        chars.add(characterId);
        Map<Long, Map<Long, Integer>> matrix = buildMatrix(filtered, chars);
        Map<Long, Integer> perDm = matrix.get(characterId);
        return perDm != null && perDm.containsKey(dmId);
    }
}

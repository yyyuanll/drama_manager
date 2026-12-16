package com.dmstore.service.support;

import com.dmstore.entity.ScriptNightTier;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.ScriptNightOverrideMapper;
import com.dmstore.mapper.ScriptNightTierMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 修仙档位写入支持：按档号差量新增/修改/移除，处理 uk_nt_start 唯一键的更新顺序。
 * 供剧本保存与独立修仙配置页共用，所有写在同一事务，任一失败回滚。
 */
@Component
@RequiredArgsConstructor
public class NightTierWriteSupport {

    private static final int DAY_SECONDS = 86400;

    private final ScriptNightTierMapper tierMapper;
    private final ScriptNightOverrideMapper overrideMapper;

    /** 新建剧本：整体插入全部档位（1~3 行） */
    public void insertAll(Long storeId, Long scriptId, List<NightRuleSnapshot.Tier> tiers) {
        for (NightRuleSnapshot.Tier t : tiers) {
            tierMapper.insert(storeId, scriptId, t.getTierNo(), t.getDayOffset(), t.getStartTime(),
                    t.getBaseCents());
        }
    }

    /** 整组替换档位（先删无引用的末档，再按顺序更新与新增） */
    public void replaceTiers(Long storeId, Long scriptId, List<NightRuleSnapshot.Tier> newTiers) {
        List<ScriptNightTier> oldRows = tierMapper.selectByScript(storeId, scriptId);
        Map<Integer, ScriptNightTier> oldByNo = new HashMap<>();
        for (ScriptNightTier old : oldRows) {
            oldByNo.put(old.getTierNo(), old);
        }
        Set<Integer> newNos = newTiers.stream().map(NightRuleSnapshot.Tier::getTierNo)
                .collect(Collectors.toSet());

        // 1. 移除：仅允许删除末档且无特殊日引用
        List<Integer> deletedNos = oldByNo.keySet().stream()
                .filter(n -> !newNos.contains(n))
                .sorted(Comparator.reverseOrder())
                .collect(Collectors.toList());
        int maxNewNo = newNos.stream().max(Integer::compareTo).orElse(0);
        for (Integer delNo : deletedNos) {
            if (delNo <= maxNewNo) {
                throw new BusinessException(ErrorCode.NIGHT_TIER_ORDER.getCode(),
                        "只能从末档开始删除（请先删除更高档位）");
            }
            List<LocalDate> dates = overrideMapper.selectDatesByTier(storeId, scriptId, delNo);
            if (!dates.isEmpty()) {
                String joined = dates.stream().map(LocalDate::toString)
                        .collect(Collectors.joining("、"));
                throw new BusinessException(ErrorCode.NIGHT_TIER_IN_USE.getCode(),
                        "第 " + delNo + " 档仍被以下特殊日覆盖引用，请先移除覆盖：" + joined);
            }
        }
        for (Integer delNo : deletedNos) {
            tierMapper.deleteTier(storeId, scriptId, delNo);
        }

        // 2. 更新：提前（升序）→ 推迟（降序），避免唯一键中间态冲突
        List<NightRuleSnapshot.Tier> earlier = new ArrayList<>();
        List<NightRuleSnapshot.Tier> later = new ArrayList<>();
        List<NightRuleSnapshot.Tier> inserts = new ArrayList<>();
        for (NightRuleSnapshot.Tier t : newTiers) {
            ScriptNightTier old = oldByNo.get(t.getTierNo());
            if (old == null) {
                inserts.add(t);
                continue;
            }
            long oldSec = sec(old.getDayOffset(), old.getStartTime());
            long newSec = sec(t.getDayOffset(), t.getStartTime());
            if (newSec < oldSec) {
                earlier.add(t);
            } else {
                later.add(t);
            }
        }
        earlier.sort(Comparator.comparing(NightRuleSnapshot.Tier::getTierNo));
        later.sort(Comparator.comparing(NightRuleSnapshot.Tier::getTierNo).reversed());
        for (NightRuleSnapshot.Tier t : earlier) {
            tierMapper.update(storeId, scriptId, t.getTierNo(), t.getDayOffset(), t.getStartTime(), t.getBaseCents());
        }
        for (NightRuleSnapshot.Tier t : later) {
            tierMapper.update(storeId, scriptId, t.getTierNo(), t.getDayOffset(), t.getStartTime(), t.getBaseCents());
        }
        inserts.sort(Comparator.comparing(NightRuleSnapshot.Tier::getTierNo));
        for (NightRuleSnapshot.Tier t : inserts) {
            tierMapper.insert(storeId, scriptId, t.getTierNo(), t.getDayOffset(), t.getStartTime(), t.getBaseCents());
        }
    }

    /** 删除剧本时物理清理档位与覆盖 */
    public void deleteAll(Long storeId, Long scriptId) {
        overrideMapper.deleteByScript(storeId, scriptId);
        tierMapper.deleteByScript(storeId, scriptId);
    }

    private static long sec(Integer dayOffset, java.time.LocalTime startTime) {
        return dayOffset.longValue() * DAY_SECONDS + startTime.toSecondOfDay();
    }
}

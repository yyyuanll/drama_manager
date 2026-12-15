package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.dto.NightRuleRow;
import com.dmstore.entity.NightShiftConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

@Mapper
public interface NightShiftConfigMapper extends BaseMapper<NightShiftConfig> {

    /** 运行时唯一取价查询：本剧本常规三档 + 开场日覆盖合并 */
    @Select("SELECT c.config_id, c.store_id, c.script_id, o.override_id, o.override_date, " +
            " c.tier1_start, c.tier1_end, COALESCE(o.tier1_amount, c.tier1_amount) AS fee1, " +
            " c.tier2_start, c.tier2_end, COALESCE(o.tier2_amount, c.tier2_amount) AS fee2, " +
            " c.tier3_start, c.tier3_end, COALESCE(o.tier3_amount, c.tier3_amount) AS fee3 " +
            "FROM night_shift_config c LEFT JOIN night_shift_override o " +
            " ON o.store_id = c.store_id AND o.script_id = c.script_id " +
            " AND o.override_date = #{openDate} AND o.deleted = 0 " +
            "WHERE c.store_id = #{storeId} AND c.script_id = #{scriptId} AND c.deleted = 0")
    NightRuleRow selectEffectiveRule(@Param("storeId") Long storeId,
                                     @Param("scriptId") Long scriptId,
                                     @Param("openDate") LocalDate openDate);
}

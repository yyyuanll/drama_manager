package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.entity.NightShiftOverride;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;

@Mapper
public interface NightShiftOverrideMapper extends BaseMapper<NightShiftOverride> {

    /** 查询任意状态（含软删）的同店同本同日覆盖行，用于唯一键冲突检测与恢复 */
    @Select("SELECT * FROM night_shift_override WHERE store_id = #{storeId} " +
            "AND script_id = #{scriptId} AND override_date = #{overrideDate} LIMIT 1")
    NightShiftOverride selectAnyByDate(@Param("storeId") Long storeId,
                                       @Param("scriptId") Long scriptId,
                                       @Param("overrideDate") LocalDate overrideDate);

    @Select("SELECT * FROM night_shift_override WHERE store_id = #{storeId} " +
            "AND script_id = #{scriptId} AND override_id = #{overrideId} LIMIT 1")
    NightShiftOverride selectAnyById(@Param("storeId") Long storeId,
                                     @Param("scriptId") Long scriptId,
                                     @Param("overrideId") Long overrideId);

    /** 恢复软删行并写入新内容 */
    @Update("UPDATE night_shift_override SET deleted = 0, override_type = #{overrideType}, " +
            "tier1_amount = #{tier1Amount,jdbcType=INTEGER}, tier2_amount = #{tier2Amount,jdbcType=INTEGER}, " +
            "tier3_amount = #{tier3Amount,jdbcType=INTEGER}, description = #{description}, " +
            "updated_at = NOW() WHERE override_id = #{overrideId}")
    int restoreRow(@Param("overrideId") Long overrideId,
                   @Param("overrideType") Integer overrideType,
                   @Param("tier1Amount") Integer tier1Amount,
                   @Param("tier2Amount") Integer tier2Amount,
                   @Param("tier3Amount") Integer tier3Amount,
                   @Param("description") String description);

    /** 显式更新全部字段（含清除档位金额为 NULL） */
    @Update("UPDATE night_shift_override SET override_date = #{overrideDate}, override_type = #{overrideType}, " +
            "tier1_amount = #{tier1Amount,jdbcType=INTEGER}, tier2_amount = #{tier2Amount,jdbcType=INTEGER}, " +
            "tier3_amount = #{tier3Amount,jdbcType=INTEGER}, description = #{description}, updated_at = NOW() " +
            "WHERE override_id = #{overrideId} AND deleted = 0")
    int updateExplicit(@Param("overrideId") Long overrideId,
                       @Param("overrideDate") LocalDate overrideDate,
                       @Param("overrideType") Integer overrideType,
                       @Param("tier1Amount") Integer tier1Amount,
                       @Param("tier2Amount") Integer tier2Amount,
                       @Param("tier3Amount") Integer tier3Amount,
                       @Param("description") String description);

    /** 物理更新（含置 deleted=1），避免逻辑删除自动条件 */
    @Update("UPDATE night_shift_override SET deleted = 1, updated_at = NOW() WHERE override_id = #{overrideId}")
    int softDeleteExplicit(@Param("overrideId") Long overrideId);
}

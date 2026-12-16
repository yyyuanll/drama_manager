package com.dmstore.mapper;

import com.dmstore.dto.NightTierRow;
import com.dmstore.entity.ScriptNightTier;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Mapper
public interface ScriptNightTierMapper {

    /** 取某剧本全部有效档位（升序） */
    @Select("SELECT store_id, script_id, tier_no, day_offset, start_time, amount_cents, created_at, updated_at " +
            "FROM script_night_tier WHERE store_id = #{storeId} AND script_id = #{scriptId} ORDER BY tier_no")
    List<ScriptNightTier> selectByScript(@Param("storeId") Long storeId, @Param("scriptId") Long scriptId);

    /** 批量取多本剧本档位（列表页摘要，避免逐本查询） */
    @Select("<script>SELECT store_id, script_id, tier_no, day_offset, start_time, amount_cents, created_at, updated_at " +
            "FROM script_night_tier WHERE store_id = #{storeId} AND script_id IN " +
            "<foreach collection='scriptIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "ORDER BY script_id, tier_no</script>")
    List<ScriptNightTier> selectByScripts(@Param("storeId") Long storeId, @Param("scriptIds") List<Long> scriptIds);

    /** 取某场全部有效档位 + 开场日覆盖合并价（预览与首次排班共用） */
    @Select("SELECT t.tier_no, t.day_offset, t.start_time, t.amount_cents AS base_cents, " +
            " o.amount_cents AS override_cents, COALESCE(o.amount_cents, t.amount_cents) AS effective_cents " +
            "FROM script_night_tier t LEFT JOIN script_night_override o " +
            " ON o.store_id = t.store_id AND o.script_id = t.script_id AND o.tier_no = t.tier_no " +
            " AND o.open_date = #{openDate} " +
            "WHERE t.store_id = #{storeId} AND t.script_id = #{scriptId} ORDER BY t.tier_no")
    List<NightTierRow> selectEffectiveTiers(@Param("storeId") Long storeId,
                                            @Param("scriptId") Long scriptId,
                                            @Param("openDate") LocalDate openDate);

    @Insert("INSERT INTO script_night_tier(store_id, script_id, tier_no, day_offset, start_time, amount_cents) " +
            "VALUES(#{storeId}, #{scriptId}, #{tierNo}, #{dayOffset}, #{startTime}, #{amountCents})")
    int insert(@Param("storeId") Long storeId,
               @Param("scriptId") Long scriptId,
               @Param("tierNo") Integer tierNo,
               @Param("dayOffset") Integer dayOffset,
               @Param("startTime") LocalTime startTime,
               @Param("amountCents") Integer amountCents);

    @Update("UPDATE script_night_tier SET day_offset = #{dayOffset}, start_time = #{startTime}, " +
            "amount_cents = #{amountCents} WHERE store_id = #{storeId} AND script_id = #{scriptId} AND tier_no = #{tierNo}")
    int update(@Param("storeId") Long storeId,
               @Param("scriptId") Long scriptId,
               @Param("tierNo") Integer tierNo,
               @Param("dayOffset") Integer dayOffset,
               @Param("startTime") LocalTime startTime,
               @Param("amountCents") Integer amountCents);

    @Delete("DELETE FROM script_night_tier WHERE store_id = #{storeId} AND script_id = #{scriptId} AND tier_no = #{tierNo}")
    int deleteTier(@Param("storeId") Long storeId, @Param("scriptId") Long scriptId, @Param("tierNo") Integer tierNo);

    @Delete("DELETE FROM script_night_tier WHERE store_id = #{storeId} AND script_id = #{scriptId}")
    int deleteByScript(@Param("storeId") Long storeId, @Param("scriptId") Long scriptId);

    /** 该档是否存在特殊日覆盖（删除档位前守卫） */
    @Select("SELECT COUNT(*) FROM script_night_override WHERE store_id = #{storeId} " +
            "AND script_id = #{scriptId} AND tier_no = #{tierNo}")
    int countOverridesByTier(@Param("storeId") Long storeId, @Param("scriptId") Long scriptId,
                             @Param("tierNo") Integer tierNo);
}

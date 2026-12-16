package com.dmstore.mapper;

import com.dmstore.entity.ScriptNightOverride;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface ScriptNightOverrideMapper {

    @Select("SELECT store_id, script_id, open_date, tier_no, amount_cents, updated_at " +
            "FROM script_night_override WHERE store_id = #{storeId} AND script_id = #{scriptId} " +
            "AND open_date >= #{start} AND open_date <= #{end} ORDER BY open_date, tier_no")
    List<ScriptNightOverride> selectByMonth(@Param("storeId") Long storeId,
                                            @Param("scriptId") Long scriptId,
                                            @Param("start") LocalDate start,
                                            @Param("end") LocalDate end);

    /** 整日替换：先删该日全部覆盖，再按请求逐条插入（同事务） */
    @Delete("DELETE FROM script_night_override WHERE store_id = #{storeId} AND script_id = #{scriptId} " +
            "AND open_date = #{openDate}")
    int deleteByDate(@Param("storeId") Long storeId, @Param("scriptId") Long scriptId,
                     @Param("openDate") LocalDate openDate);

    @Insert("INSERT INTO script_night_override(store_id, script_id, open_date, tier_no, amount_cents) " +
            "VALUES(#{storeId}, #{scriptId}, #{openDate}, #{tierNo}, #{amountCents})")
    int insert(@Param("storeId") Long storeId,
               @Param("scriptId") Long scriptId,
               @Param("openDate") LocalDate openDate,
               @Param("tierNo") Integer tierNo,
               @Param("amountCents") Integer amountCents);

    @Delete("DELETE FROM script_night_override WHERE store_id = #{storeId} AND script_id = #{scriptId}")
    int deleteByScript(@Param("storeId") Long storeId, @Param("scriptId") Long scriptId);

    /** 某档被引用的覆盖日期清单（删除末档前守卫提示） */
    @Select("SELECT DISTINCT open_date FROM script_night_override WHERE store_id = #{storeId} " +
            "AND script_id = #{scriptId} AND tier_no = #{tierNo} ORDER BY open_date")
    List<LocalDate> selectDatesByTier(@Param("storeId") Long storeId, @Param("scriptId") Long scriptId,
                                      @Param("tierNo") Integer tierNo);
}

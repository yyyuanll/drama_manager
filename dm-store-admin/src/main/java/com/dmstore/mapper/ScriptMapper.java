package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.entity.Script;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ScriptMapper extends BaseMapper<Script> {

    @Select("SELECT * FROM `script` WHERE store_id = #{storeId} AND script_id = #{scriptId} " +
            "AND deleted = 0 FOR UPDATE")
    Script lockById(@Param("storeId") Long storeId, @Param("scriptId") Long scriptId);
}

package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.entity.DmStaff;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DmStaffMapper extends BaseMapper<DmStaff> {

    /** 写事务内锁定本店员工行（乐观锁版本复核前使用） */
    @Select("SELECT * FROM dm_staff WHERE store_id = #{storeId} AND dm_id = #{dmId} AND deleted = 0 FOR UPDATE")
    DmStaff lockById(@Param("storeId") Long storeId, @Param("dmId") Long dmId);
}

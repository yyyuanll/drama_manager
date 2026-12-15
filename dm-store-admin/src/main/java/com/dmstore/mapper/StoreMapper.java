package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.entity.Store;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StoreMapper extends BaseMapper<Store> {

    /** 写事务开始时锁定门店行，串行化同店短写事务 */
    @Select("SELECT store_id FROM store WHERE store_id = #{storeId} AND deleted = 0 FOR UPDATE")
    Long lockStore(@Param("storeId") Long storeId);
}

package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.dto.LeaveCalendarRow;
import com.dmstore.entity.LeaveRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface LeaveRecordMapper extends BaseMapper<LeaveRecord> {

    /** 排班日历月度请假名单：一次批量查询与展示月可能相交的本店生效请假 */
    List<LeaveCalendarRow> selectCalendarLeaves(@Param("storeId") Long storeId,
                                                @Param("firstDay") LocalDate firstDay,
                                                @Param("nextMonthStart") LocalDate nextMonthStart,
                                                @Param("active") Integer active);
}

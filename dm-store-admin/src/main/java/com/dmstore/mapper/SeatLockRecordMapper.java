package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.entity.SeatLockRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SeatLockRecordMapper extends BaseMapper<SeatLockRecord> {

    /** 仍占用排班的锁（releaseLock 写 0、init 注释为 2，均视为非占用） */
    @Select("SELECT COUNT(*) FROM seat_lock_record WHERE schedule_id = #{scheduleId} " +
            "AND deleted = 0 AND status NOT IN (0, 2, 3)")
    long countActiveBySchedule(@Param("scheduleId") Long scheduleId);
}

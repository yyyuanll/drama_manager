package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.entity.ScheduleCharacterAssignment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalTime;

@Mapper
public interface ScheduleCharacterAssignmentMapper extends BaseMapper<ScheduleCharacterAssignment> {

    @Select("SELECT COUNT(*) > 0 FROM schedule_character_assignment sca " +
            "JOIN script_character sc ON sca.character_id = sc.character_id AND sc.role_type = 1 AND sc.deleted = 0 " +
            "JOIN schedule s ON sca.schedule_id = s.schedule_id AND s.deleted = 0 " +
            "WHERE sca.dm_id = #{dmId} AND s.schedule_date = #{scheduleDate} " +
            "AND s.status IN (1,2,3) AND s.start_time < #{endTime} AND s.end_time > #{startTime} " +
            "AND sca.deleted = 0")
    boolean hasMajorRoleConflict(@Param("dmId") Long dmId,
                                 @Param("scheduleDate") LocalDate scheduleDate,
                                 @Param("startTime") LocalTime startTime,
                                 @Param("endTime") LocalTime endTime);
}

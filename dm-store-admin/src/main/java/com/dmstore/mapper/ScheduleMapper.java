package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.dto.ConflictRow;
import com.dmstore.entity.Schedule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ScheduleMapper extends BaseMapper<Schedule> {

    Schedule lockById(@Param("storeId") Long storeId, @Param("scheduleId") Long scheduleId);

    List<ConflictRow> selectMajorRoleConflicts(@Param("storeId") Long storeId,
                                               @Param("dmIds") List<Long> dmIds,
                                               @Param("startsAt") LocalDateTime startsAt,
                                               @Param("endsAt") LocalDateTime endsAt,
                                               @Param("excludeScheduleId") Long excludeScheduleId);

    List<ConflictRow> selectRoomConflicts(@Param("storeId") Long storeId,
                                          @Param("roomKey") String roomKey,
                                          @Param("startsAt") LocalDateTime startsAt,
                                          @Param("endsAt") LocalDateTime endsAt,
                                          @Param("excludeScheduleId") Long excludeScheduleId);

    List<ConflictRow> selectLeadConflictScheduleIds(@Param("storeId") Long storeId,
                                                    @Param("dmIds") List<Long> dmIds,
                                                    @Param("startsAt") LocalDateTime startsAt,
                                                    @Param("endsAt") LocalDateTime endsAt,
                                                    @Param("excludeScheduleId") Long excludeScheduleId);

    /** 查询引用了指定角色且尚未结束、未取消的排班（移除/变更角色类型前校验） */
    List<Schedule> selectFutureSchedulesByCharacterIds(@Param("storeId") Long storeId,
                                                       @Param("characterIds") List<Long> characterIds,
                                                       @Param("asOf") LocalDateTime asOf);

    /** 工资取数：门店某开场月内已到期（ends_at <= asOf）且未取消的有效场次 */
    List<Schedule> selectDueForPayroll(@Param("storeId") Long storeId,
                                       @Param("monthStart") LocalDate monthStart,
                                       @Param("nextMonthStart") LocalDate nextMonthStart,
                                       @Param("asOf") LocalDateTime asOf);

    /** 确认前校验：该 DM 当月是否存在未取消且预计尚未结束的分配 */
    int countUnfinishedAssignmentsForDm(@Param("storeId") Long storeId,
                                        @Param("dmId") Long dmId,
                                        @Param("monthStart") LocalDate monthStart,
                                        @Param("nextMonthStart") LocalDate nextMonthStart,
                                        @Param("asOf") LocalDateTime asOf);

    /** 违约/调班等场景：查询某 DM 在给定时间区间的有效排班（已分配） */
    List<Schedule> selectActiveByDmOverlap(@Param("storeId") Long storeId,
                                           @Param("dmId") Long dmId,
                                           @Param("startsAt") LocalDateTime startsAt,
                                           @Param("endsAt") LocalDateTime endsAt);
}

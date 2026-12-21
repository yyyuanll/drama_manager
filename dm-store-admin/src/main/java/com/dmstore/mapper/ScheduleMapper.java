package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.dto.ConflictRow;
import com.dmstore.dto.ScheduleAssignmentRow;
import com.dmstore.entity.Schedule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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

    /** 请假冲突校验的当前读版本（锁定匹配排班行，避免 REPEATABLE READ 复用旧快照） */
    List<Schedule> selectActiveByDmOverlapForUpdate(@Param("storeId") Long storeId,
                                                    @Param("dmId") Long dmId,
                                                    @Param("startsAt") LocalDateTime startsAt,
                                                    @Param("endsAt") LocalDateTime endsAt);

    /** 删除技能前守卫：按门店/剧本/DM 查询进行中或未来未取消场次的角色分配 */
    List<ScheduleAssignmentRow> selectFutureAssignmentsByDmScript(@Param("storeId") Long storeId,
                                                                  @Param("scriptId") Long scriptId,
                                                                  @Param("dmId") Long dmId,
                                                                  @Param("asOf") LocalDateTime asOf);

    /** 删除剧本前守卫：查询进行中或未来的未取消排班（不依赖是否有角色分配） */
    List<Schedule> selectBlockingSchedulesForScript(@Param("storeId") Long storeId,
                                                    @Param("scriptId") Long scriptId,
                                                    @Param("asOf") LocalDateTime asOf);

    /** 删除角色技能前守卫：该 DM 是否仍有进行中/未来有效排班引用该角色 */
    @Select("SELECT DISTINCT s.* FROM `schedule` s JOIN schedule_character_assignment a " +
            " ON a.schedule_id = s.schedule_id AND a.store_id = s.store_id AND a.script_id = s.script_id " +
            " AND a.deleted = 0 WHERE s.store_id = #{storeId} AND s.deleted = 0 AND s.status <> 5 " +
            " AND s.ends_at > #{asOf} AND a.dm_id = #{dmId} AND a.character_id = #{characterId} " +
            " ORDER BY s.starts_at")
    List<Schedule> selectFutureSchedulesByDmCharacter(@Param("storeId") Long storeId,
                                                      @Param("dmId") Long dmId,
                                                      @Param("characterId") Long characterId,
                                                      @Param("asOf") LocalDateTime asOf);
}

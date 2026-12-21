package com.dmstore.service.impl;

import com.dmstore.entity.Schedule;
import com.dmstore.entity.Script;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmSkillMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.ScriptCharacterMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.ScriptNightTierMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.service.support.NightTierCalculator;
import com.dmstore.service.support.NightTierWriteSupport;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ScriptServiceDeleteTest {

    @Mock private ScriptMapper scriptMapper;
    @Mock private ScriptCharacterMapper scriptCharacterMapper;
    @Mock private ScriptNightTierMapper scriptNightTierMapper;
    @Mock private DmSkillMapper dmSkillMapper;
    @Mock private ScheduleMapper scheduleMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private SecurityUtil securityUtil;
    @Mock private SnowflakeIdUtil snowflakeIdUtil;
    @Mock private NightTierWriteSupport nightTierWriteSupport;

    private ScriptServiceImpl service;

    private static final Long STORE_ID = 1L;
    private static final Long SCRIPT_ID = 200L;

    @BeforeEach
    void setUp() {
        Clock fixed = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneId.of("Asia/Shanghai"));
        service = new ScriptServiceImpl(scriptMapper, scriptCharacterMapper, scriptNightTierMapper,
                dmSkillMapper, scheduleMapper, storeMapper, securityUtil, snowflakeIdUtil,
                new NightTierCalculator(), nightTierWriteSupport, fixed);
        when(securityUtil.getCurrentStoreId()).thenReturn(STORE_ID);
        when(storeMapper.lockStore(any())).thenReturn(STORE_ID);
        Script script = new Script();
        script.setScriptId(SCRIPT_ID);
        script.setStoreId(STORE_ID);
        script.setName("雾港");
        script.setStatus(1);
        when(scriptMapper.lockById(STORE_ID, SCRIPT_ID)).thenReturn(script);
        when(scriptCharacterMapper.selectList(any())).thenReturn(List.of());
    }

    @Test
    void delete_blockedByInProgressOrFutureScheduleWritesNothing() {
        Schedule running = schedule(801L, LocalDate.of(2026, 12, 21), LocalTime.of(14, 0));
        Schedule future = schedule(802L, LocalDate.of(2026, 12, 25), LocalTime.of(19, 0));
        when(scheduleMapper.selectBlockingSchedulesForScript(any(), any(), any()))
                .thenReturn(List.of(running, future));

        assertThatThrownBy(() -> service.delete(SCRIPT_ID))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ErrorCode.CONFLICT.getCode());
                    assertThat(be.getMessage()).contains("801").contains("802").contains("先改排或取消");
                });
        verify(scriptMapper, never()).deleteById(any(Long.class));
        verify(scriptCharacterMapper, never()).delete(any());
        verify(nightTierWriteSupport, never()).deleteAll(any(), any());
        verify(dmSkillMapper, never()).delete(any());
    }

    @Test
    void delete_allowedWhenOnlyEndedCancelledOrSoftDeleted() {
        when(scheduleMapper.selectBlockingSchedulesForScript(any(), any(), any())).thenReturn(List.of());

        service.delete(SCRIPT_ID);

        verify(scheduleMapper).selectBlockingSchedulesForScript(
                org.mockito.ArgumentMatchers.eq(STORE_ID),
                org.mockito.ArgumentMatchers.eq(SCRIPT_ID),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class));
        verify(scriptMapper).deleteById(SCRIPT_ID);
        verify(scriptCharacterMapper).delete(any());
        verify(nightTierWriteSupport).deleteAll(STORE_ID, SCRIPT_ID);
    }

    private Schedule schedule(Long id, LocalDate date, LocalTime start) {
        Schedule s = new Schedule();
        s.setScheduleId(id);
        s.setStoreId(STORE_ID);
        s.setScriptId(SCRIPT_ID);
        s.setScheduleDate(date);
        s.setStartTime(start);
        s.setEndDate(date);
        s.setEndTime(start.plusHours(2));
        s.setStatus(2);
        return s;
    }
}

package com.dmstore.service.support;

import com.dmstore.entity.LeaveRecord;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 请假区间统一转换工具：
 * - 整日假：startDate 00:00 ~ endDate+1 00:00（开始、结束日期均包含）
 * - 限时假：startDate startTime ~ endDate endTime（严格半开区间）
 * - 历史记录时间字段不成对时，与现行排班读取口径一致按整日假处理，并返回异常标记
 */
public final class LeaveTimeSupport {

    private LeaveTimeSupport() {
    }

    public record Interval(LocalDateTime start, LocalDateTime end, boolean malformed) {
        /** 严格半开区间：leaveStart < rangeEnd 且 leaveEnd > rangeStart */
        public boolean overlaps(LocalDateTime rangeStart, LocalDateTime rangeEnd) {
            return start.isBefore(rangeEnd) && end.isAfter(rangeStart);
        }

        public boolean overlapsDay(LocalDate day) {
            return overlaps(day.atStartOfDay(), day.plusDays(1).atStartOfDay());
        }
    }

    public static Interval of(LeaveRecord record) {
        return of(record.getStartDate(), record.getEndDate(), record.getStartTime(), record.getEndTime());
    }

    public static Interval of(LeaveRecord record, LocalDate fallbackStart, LocalDate fallbackEnd) {
        LocalDate startDate = record.getStartDate() != null ? record.getStartDate() : fallbackStart;
        LocalDate endDate = record.getEndDate() != null ? record.getEndDate() : fallbackEnd;
        return of(startDate, endDate, record.getStartTime(), record.getEndTime());
    }

    public static Interval of(LocalDate startDate, LocalDate endDate,
                              LocalTime startTime, LocalTime endTime) {
        boolean hasStart = startTime != null;
        boolean hasEnd = endTime != null;
        boolean malformed = hasStart != hasEnd;
        if (hasStart && hasEnd) {
            LocalDateTime start = LocalDateTime.of(startDate, startTime);
            LocalDateTime end = LocalDateTime.of(endDate, endTime);
            return new Interval(start, end, false);
        }
        // 整日假（含历史记录时间字段不成对的情况）
        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = endDate.plusDays(1).atStartOfDay();
        return new Interval(start, end, malformed);
    }
}

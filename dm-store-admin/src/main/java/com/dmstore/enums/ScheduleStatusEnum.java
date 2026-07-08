package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum ScheduleStatusEnum {
    DRAFT(1, "草稿"),
    PUBLISHED(2, "已排班"),
    IN_PROGRESS(3, "执行中"),
    COMPLETED(4, "已完成"),
    CANCELLED(5, "已取消");

    private final int code;
    private final String name;

    ScheduleStatusEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}

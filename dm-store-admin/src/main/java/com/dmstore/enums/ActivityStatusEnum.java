package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum ActivityStatusEnum {
    DRAFT(1, "草稿"),
    IN_PROGRESS(2, "进行中"),
    ENDED(3, "已结束"),
    CANCELLED(4, "已取消");

    private final int code;
    private final String name;

    ActivityStatusEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}

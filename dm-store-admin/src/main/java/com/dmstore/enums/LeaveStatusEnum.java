package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum LeaveStatusEnum {
    ACTIVE(1, "生效"),
    CANCELLED(2, "已取消");

    private final int code;
    private final String name;

    LeaveStatusEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}

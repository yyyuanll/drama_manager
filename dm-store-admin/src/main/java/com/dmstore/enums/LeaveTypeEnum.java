package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum LeaveTypeEnum {
    PERSONAL(1, "事假"),
    SICK(2, "病假"),
    ANNUAL(3, "年假"),
    COMPENSATORY(4, "调休"),
    OTHER(5, "其他");

    private final int code;
    private final String name;

    LeaveTypeEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}

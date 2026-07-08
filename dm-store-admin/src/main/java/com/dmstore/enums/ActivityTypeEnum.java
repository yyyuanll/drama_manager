package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum ActivityTypeEnum {
    HOLIDAY(1, "节日"),
    ANNIVERSARY(2, "周年庆"),
    PROMOTION(3, "促销"),
    CUSTOM(4, "自定义");

    private final int code;
    private final String name;

    ActivityTypeEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}

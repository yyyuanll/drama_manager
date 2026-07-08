package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum PayslipStatusEnum {
    DRAFT(1, "草稿"),
    CONFIRMED(2, "已确认"),
    PAID(3, "已发放");

    private final int code;
    private final String name;

    PayslipStatusEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}
